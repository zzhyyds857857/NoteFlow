package com.zzh.noteflow.comment.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.zzh.framework.common.constant.DateConstants;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.util.DateUtils;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.comment.biz.cache.CommentCacheManager;
import com.zzh.noteflow.comment.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.comment.biz.domain.dataobject.CommentDO;
import com.zzh.noteflow.comment.biz.domain.mapper.CommentDOMapper;
import com.zzh.noteflow.comment.biz.domain.mapper.NoteCountDOMapper;
import com.zzh.noteflow.comment.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.comment.biz.model.dto.FindCommentPageListReqDTO;
import com.zzh.noteflow.comment.biz.model.vo.FindCommentItemRspVO;
import com.zzh.noteflow.comment.biz.rpc.KeyValueRpcService;
import com.zzh.noteflow.comment.biz.rpc.UserRpcService;
import com.zzh.noteflow.kv.dto.req.FindCommentContentReqDTO;
import com.zzh.noteflow.kv.dto.rsp.FindCommentContentRspVO;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 一级评论查询领域服务：负责一级评论分页查询、热点 ZSet/本地缓存/Redis 读取、首条二级回复拼装与热度排序
 */
@Service
@Slf4j
public class CommentOneLevelQueryService {

    @Resource
    private CommentDOMapper commentDOMapper;
    @Resource
    private NoteCountDOMapper noteCountDOMapper;
    @Resource
    private KeyValueRpcService keyValueRpcService;
    @Resource
    private UserRpcService userRpcService;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;
    @Resource
    private CommentCacheManager commentCacheManager;
    @Resource
    private CommentCacheSyncService commentCacheSyncService;

    /**
     * 一级评论按热度降序、同热度按评论 ID 降序（保证与 Redis ZSet 排序语义一致）
     */
    private static final Comparator<FindCommentItemRspVO> COMMENT_HEAT_DESC_COMPARATOR = Comparator
            .comparing((FindCommentItemRspVO vo) -> Objects.nonNull(vo.getHeat()) ? vo.getHeat() : 0D)
            .reversed()
            .thenComparing(Comparator.comparing(FindCommentItemRspVO::getCommentId,
                    Comparator.nullsLast(Comparator.reverseOrder())));

    /**
     * 评论列表分页查询
     *
     * @param findCommentPageListReqDTO
     * @return
     */
    public PageResponse<FindCommentItemRspVO> findCommentPageList(FindCommentPageListReqDTO findCommentPageListReqDTO) {
        // 笔记 ID
        Long noteId = findCommentPageListReqDTO.getNoteId();
        // 当前页码
        Integer pageNo = findCommentPageListReqDTO.getPageNo();
        // 每页展示一级评论数
        long pageSize = 10;

        // 构建评论总数 Redis Key
        String noteCommentTotalKey = RedisKeyConstants.buildNoteCommentTotalKey(noteId);
        // 先从 Redis 中查询该笔记的评论总数
        Number commentTotal = (Number) redisTemplate.opsForHash()
                .get(noteCommentTotalKey, RedisKeyConstants.FIELD_COMMENT_TOTAL);
        long count = Objects.isNull(commentTotal) ? 0L : commentTotal.longValue();

        // 若缓存不存在，则查询数据库
        if (Objects.isNull(commentTotal)) {
            // 查询评论总数 (从 t_note_count 笔记计数表查，提升查询性能, 避免 count(*))
            Long dbCount = noteCountDOMapper.selectCommentTotalByNoteId(noteId);

            // 若数据库中也不存在，则抛出业务异常
            if (Objects.isNull(dbCount)) {
                throw new BizException(ResponseCodeEnum.COMMENT_NOT_FOUND);
            }

            count = dbCount;
            // 异步将评论总数同步到 Redis 中
            threadPoolTaskExecutor.execute(() ->
                    commentCacheSyncService.syncNoteCommentTotal2Redis(noteCommentTotalKey, dbCount)
            );
        }

        // 若评论总数为 0，则直接响应
        if (count == 0) {
            return PageResponse.success(null, pageNo, 0);
        }

        // 分页返参
        List<FindCommentItemRspVO> commentRspVOS = Lists.newArrayList();

        // 计算分页查询的偏移量 offset
        long offset = PageResponse.getOffset(pageNo, pageSize);

        // 评论分页缓存使用 ZSET + STRING 实现
        // 构建评论 ZSET Key
        String commentZSetKey = RedisKeyConstants.buildCommentListKey(noteId);
        // 先判断 ZSET 是否存在
        boolean hasKey = redisTemplate.hasKey(commentZSetKey);

        // 若不存在
        if (!hasKey) {
            // 异步将热点评论同步到 redis 中（最多同步 500 条）
            threadPoolTaskExecutor.execute(() ->
                    commentCacheSyncService.syncHeatComments2Redis(commentZSetKey, noteId));
        }

        // 若 ZSET 缓存存在, 并且查询的是前 50 页的评论
        if (hasKey && offset < 500) {
            // 按照热度值降序分页切片获取 ZSET 中当前页的评论 ID
            Set<Object> commentIds = redisTemplate.opsForZSet()
                    .reverseRangeByScore(commentZSetKey, -Double.MAX_VALUE, Double.MAX_VALUE, offset, pageSize);
            if (CollUtil.isNotEmpty(commentIds)) {
                // 构建查询本地缓存的 Key 集合
                List<Long> localCacheKeys = commentIds.stream()
                        .map(commentId -> Long.valueOf(commentId.toString()))
                        .toList();

                // 先查询本地缓存中的评论详情 Json（使用纯只读 getAllPresent，绝不向本地缓存写入空串占位）
                List<Long> localCacheExpiredCommentIds = Lists.newArrayList();
                Map<Long, String> commentIdAndDetailJsonMap = commentCacheManager.getAllPresent(localCacheKeys);
                for (Long commentId : localCacheKeys) {
                    String commentJson = commentIdAndDetailJsonMap.get(commentId);
                    if (StringUtils.isNotBlank(commentJson)) {
                        FindCommentItemRspVO commentRspVO = JsonUtils.parseObject(commentJson, FindCommentItemRspVO.class);
                        commentRspVOS.add(commentRspVO);
                    } else {
                        localCacheExpiredCommentIds.add(commentId);
                    }
                }

                // 若 localCacheExpiredCommentIds 为空，说明当前页评论详情全部命中本地缓存，直接响应返参
                if (CollUtil.isEmpty(localCacheExpiredCommentIds)) {
                    // 计数数据需要从 Redis 中查 并设置到对应的 VO 评论实体类中
                    if (CollUtil.isNotEmpty(commentRspVOS)) {
                        commentCacheSyncService.setCommentCountData(commentRspVOS, localCacheExpiredCommentIds);
                        commentRspVOS = commentRspVOS.stream()
                                .sorted(COMMENT_HEAT_DESC_COMPARATOR)
                                .collect(Collectors.toList());
                    }

                    return PageResponse.success(commentRspVOS, pageNo, count, pageSize);
                }

                // 构建 MGET 批量查询本地缓存中不存在的评论数据的 Key 集合
                List<String> commentIdKeys = localCacheExpiredCommentIds.stream()
                        .map(RedisKeyConstants::buildCommentDetailKey)
                        .toList();

                // MGET 批量获取评论数据
                List<Object> commentsJsonList = redisTemplate.opsForValue().multiGet(commentIdKeys);

                // 可能存在部分评论不在缓存中，已经过期被删除或刚发布未回填，这些评论 ID 需要提取出来查数据库
                List<Long> expiredCommentIds = Lists.newArrayList();
                for (int i = 0; i < localCacheExpiredCommentIds.size(); i++) {
                    Object rawJson = (CollUtil.isNotEmpty(commentsJsonList) && i < commentsJsonList.size())
                            ? commentsJsonList.get(i) : null;
                    String commentJson = Objects.nonNull(rawJson) ? rawJson.toString() : null;
                    if (StringUtils.isNotBlank(commentJson)) {
                        // 缓存中存在的评论 Json，直接转换为 VO 添加到返参集合中
                        FindCommentItemRspVO commentRspVO = JsonUtils.parseObject(commentJson, FindCommentItemRspVO.class);
                        commentRspVOS.add(commentRspVO);
                    } else {
                        // 评论失效，按 localCacheExpiredCommentIds 对应下标添加到失效评论列表
                        expiredCommentIds.add(localCacheExpiredCommentIds.get(i));
                    }
                }

                // 对于缓存中存在的评论详情, 需要再次查询其计数数据
                if (CollUtil.isNotEmpty(commentRspVOS)) {
                    commentCacheSyncService.setCommentCountData(commentRspVOS, expiredCommentIds);
                }

                // 对于不存在的一级评论，需要批量从数据库中查询，并添加到 commentRspVOS 中
                if (CollUtil.isNotEmpty(expiredCommentIds)) {
                    List<CommentDO> commentDOS = commentDOMapper.selectByCommentIds(expiredCommentIds);
                    getCommentDataAndSync2Redis(commentDOS, noteId, commentRspVOS);
                }
            }

            // 按热度值降序、同热度按评论 ID 降序排列
            commentRspVOS = commentRspVOS.stream()
                    .sorted(COMMENT_HEAT_DESC_COMPARATOR)
                    .collect(Collectors.toList());

            // 异步将评论详情，同步到本地缓存
            if (CollUtil.isNotEmpty(commentRspVOS)) {
                commentCacheSyncService.syncCommentDetail2LocalCache(commentRspVOS);
            }

            return PageResponse.success(commentRspVOS, pageNo, count, pageSize);
        }

        // 缓存中没有，则查询数据库
        // 查询一级评论
        List<CommentDO> oneLevelCommentDOS = commentDOMapper.selectPageList(noteId, offset, pageSize);
        getCommentDataAndSync2Redis(oneLevelCommentDOS, noteId, commentRspVOS);

        // 异步将评论详情，同步到本地缓存
        commentCacheSyncService.syncCommentDetail2LocalCache(commentRspVOS);

        return PageResponse.success(commentRspVOS, pageNo, count, pageSize);
    }

    /**
     * 获取一级评论数据，并同步到本地缓存中
     *
     * @param oneLevelCommentDOS
     * @param noteId
     * @param commentRspVOS
     */
    private void getCommentDataAndSync2Redis(List<CommentDO> oneLevelCommentDOS, Long noteId, List<FindCommentItemRspVO> commentRspVOS) {
        if (CollUtil.isEmpty(oneLevelCommentDOS)) {
            return;
        }
        // 过滤出所有最早回复的二级评论 ID
        List<Long> twoLevelCommentIds = oneLevelCommentDOS.stream()
                .map(CommentDO::getFirstReplyCommentId)
                .filter(firstReplyCommentId -> firstReplyCommentId != 0)
                .toList();

        // 查询二级评论
        Map<Long, CommentDO> commentIdAndDOMap = null;
        List<CommentDO> twoLevelCommonDOS = null;
        if (CollUtil.isNotEmpty(twoLevelCommentIds)) {
            twoLevelCommonDOS = commentDOMapper.selectTwoLevelCommentByIds(twoLevelCommentIds);

            // 转 Map 集合，方便后续拼装数据
            commentIdAndDOMap = twoLevelCommonDOS.stream()
                    .collect(Collectors.toMap(CommentDO::getId, commentDO -> commentDO));
        }

        // 调用 KV 服务需要的入参 评论内容 Key 集合
        List<FindCommentContentReqDTO> findCommentContentReqDTOS = Lists.newArrayList();
        // 调用用户服务的入参
        List<Long> userIds = Lists.newArrayList();

        // 将一级评论和二级评论合并到一起
        List<CommentDO> allCommentDOS = Lists.newArrayList();
        CollUtil.addAll(allCommentDOS, oneLevelCommentDOS);
        CollUtil.addAll(allCommentDOS, twoLevelCommonDOS);

        // 循环提取 RPC 调用需要的入参数据
        allCommentDOS.forEach(commentDO -> {
            // 构建调用 KV 服务批量查询评论内容的入参
            Boolean isContentEmpty = commentDO.getIsContentEmpty();
            if (!isContentEmpty) {
                FindCommentContentReqDTO findCommentContentReqDTO = FindCommentContentReqDTO.builder()
                        .contentId(commentDO.getContentUuid())
                        .yearMonth(DateConstants.DATE_FORMAT_Y_M.format(commentDO.getCreateTime()))
                        .build();
                findCommentContentReqDTOS.add(findCommentContentReqDTO);
            }
            // 构建调用用户服务批量查询用户信息的入参
            userIds.add(commentDO.getUserId());
        });

        // RPC: 调用 KV 服务，批量获取一级评论和二级评论内容
        List<FindCommentContentRspVO> findCommentContentRspVOS =
                keyValueRpcService.batchFindCommentContent(noteId, findCommentContentReqDTOS);

        // 评论内容集合转 Map<contentUuid,content>, 方便后续拼装数据
        Map<String, String> commentUuidAndContentMap = null;
        if (CollUtil.isNotEmpty(findCommentContentRspVOS)) {
            commentUuidAndContentMap = findCommentContentRspVOS.stream()
                    .collect(Collectors.toMap(FindCommentContentRspVO::getContentId, FindCommentContentRspVO::getContent));
        }

        // RPC: 调用用户服务，批量获取一级评论和二级评论用户信息（头像、昵称等）
        List<FindUserByIdRspVO> findUserByIdRspVOS = userRpcService.findByIds(userIds);

        // 用户信息集合转 Map<userId,findUserByIdRspVO>, 方便后续拼装数据
        Map<Long, FindUserByIdRspVO> userIdAndVOMap = null;
        if (CollUtil.isNotEmpty(findUserByIdRspVOS)) {
            userIdAndVOMap = findUserByIdRspVOS.stream()
                    .collect(Collectors.toMap(FindUserByIdRspVO::getId, FindUserByIdRspVO -> FindUserByIdRspVO));
        }

        // DO 转 VO, 组合拼装一二级评论数据
        for (CommentDO commentDO : oneLevelCommentDOS) {
            // 一级评论
            Long userId = commentDO.getUserId();
            // 构建一级评论返回数据
            FindCommentItemRspVO oneLevelCommentRspVO = FindCommentItemRspVO.builder()
                    .userId(userId)
                    .commentId(commentDO.getId())
                    .imageUrl(commentDO.getImageUrl())
                    .createTime(DateUtils.formatRelativeTime(commentDO.getCreateTime()))
                    .likeTotal(commentDO.getLikeTotal())
                    .childCommentTotal(commentDO.getChildCommentTotal())
                    .heat(commentDO.getHeat())
                    .build();

            // 设置一级评论用户信息
            setUserInfo(commentIdAndDOMap, userIdAndVOMap, userId, oneLevelCommentRspVO);
            // 设置一级评论内容
            setCommentContent(commentUuidAndContentMap, commentDO, oneLevelCommentRspVO);

            // 获得最早一条二级评论Id
            Long firstReplyCommentId = commentDO.getFirstReplyCommentId();
            // 若存在二级评论
            if (CollUtil.isNotEmpty(commentIdAndDOMap)) {
                // 获得最早一条二级评论数据
                CommentDO firstReplyCommentDO = commentIdAndDOMap.get(firstReplyCommentId);
                if (Objects.nonNull(firstReplyCommentDO)) {
                    // 获得最早一条二级评论用户Id
                    Long firstReplyCommentUserId = firstReplyCommentDO.getUserId();
                    // 构建二级评论返回数据
                    FindCommentItemRspVO firstReplyCommentRspVO = FindCommentItemRspVO.builder()
                            .userId(firstReplyCommentDO.getUserId())
                            .commentId(firstReplyCommentDO.getId())
                            .imageUrl(firstReplyCommentDO.getImageUrl())
                            .createTime(DateUtils.formatRelativeTime(firstReplyCommentDO.getCreateTime()))
                            .likeTotal(firstReplyCommentDO.getLikeTotal())
                            .heat(firstReplyCommentDO.getHeat())
                            .build();

                    // 设置二级评论用户信息
                    setUserInfo(commentIdAndDOMap, userIdAndVOMap, firstReplyCommentUserId, firstReplyCommentRspVO);

                    // 设置一级评论的最早一条二级评论
                    oneLevelCommentRspVO.setFirstReplyComment(firstReplyCommentRspVO);
                    // 笔记内容
                    setCommentContent(commentUuidAndContentMap, firstReplyCommentDO, firstReplyCommentRspVO);
                }
            }
            // 返回参数 一级评论里面嵌套二级评论
            commentRspVOS.add(oneLevelCommentRspVO);
        }
        // 异步将笔记详情，同步到 Redis 中
        threadPoolTaskExecutor.execute(() -> {
            // 准备批量写入的数据
            Map<String, String> data = Maps.newHashMap();
            commentRspVOS.forEach(commentRspVO -> {
                // 评论 ID
                Long commentId = commentRspVO.getCommentId();
                // 构建 Key
                String key = RedisKeyConstants.buildCommentDetailKey(commentId);
                data.put(key, JsonUtils.toJsonString(commentRspVO));
            });

            // 使用 Redis Pipeline 提升写入性能
            commentCacheSyncService.batchAddCommentDetailJson2Redis(data);
        });
    }

    /**
     * 设置用户信息
     *
     * @param commentIdAndDOMap
     * @param userIdAndVOMap
     * @param userId
     * @param oneLevelCommentRspVO
     */
    private static void setUserInfo(Map<Long, CommentDO> commentIdAndDOMap, Map<Long, FindUserByIdRspVO> userIdAndVOMap, Long userId, FindCommentItemRspVO oneLevelCommentRspVO) {
        FindUserByIdRspVO findUserByIdRspVO = userIdAndVOMap.get(userId);
        if (Objects.nonNull(findUserByIdRspVO)) {
            oneLevelCommentRspVO.setAvatar(findUserByIdRspVO.getAvatar());
            oneLevelCommentRspVO.setNickname(findUserByIdRspVO.getNickName());
        }
    }

    /**
     * 设置评论内容
     *
     * @param commentUuidAndContentMap
     * @param commentDO1
     * @param firstReplyCommentRspVO
     */
    private static void setCommentContent(Map<String, String> commentUuidAndContentMap, CommentDO commentDO1, FindCommentItemRspVO firstReplyCommentRspVO) {
        if (CollUtil.isNotEmpty(commentUuidAndContentMap)) {
            String contentUuid = commentDO1.getContentUuid();
            if (Objects.nonNull(contentUuid)) {
                firstReplyCommentRspVO.setContent(commentUuidAndContentMap.get(contentUuid));
            }
        }
    }
}
