package com.zzh.noteflow.note.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.framework.common.util.NumberUtils;
import com.zzh.noteflow.count.vo.FindNoteCountsByIdRspVO;
import com.zzh.noteflow.note.biz.cache.NoteDetailCacheManager;
import com.zzh.noteflow.note.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteCollectionDO;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteCursorItemDO;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteDO;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteLikeDO;
import com.zzh.noteflow.note.biz.domain.mapper.NoteCollectionDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.NoteDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.NoteLikeDOMapper;
import com.zzh.noteflow.note.biz.enums.NoteCollectLuaResultEnum;
import com.zzh.noteflow.note.biz.enums.NoteLikeLuaResultEnum;
import com.zzh.noteflow.note.biz.enums.NoteStatusEnum;
import com.zzh.noteflow.note.biz.enums.NoteTypeEnum;
import com.zzh.noteflow.note.biz.enums.NoteVisibleEnum;
import com.zzh.noteflow.note.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.note.biz.model.dto.FindNoteDetailReqDTO;
import com.zzh.noteflow.note.biz.model.dto.FindNoteIsLikedAndCollectedReqDTO;
import com.zzh.noteflow.note.biz.model.dto.FindPublishedNoteListReqDTO;
import com.zzh.noteflow.note.biz.model.vo.FindNoteDetailRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindNoteIsLikedAndCollectedRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindPublishedNoteListRspVO;
import com.zzh.noteflow.note.biz.model.vo.NoteItemRspVO;
import com.zzh.noteflow.note.biz.rpc.CountRpcService;
import com.zzh.noteflow.note.biz.rpc.KeyValueRpcService;
import com.zzh.noteflow.note.biz.rpc.UserRpcService;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import jakarta.annotation.Resource;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 笔记查询领域服务：负责笔记详情两级缓存查询、作者主页已发布列表与点赞/收藏态查询
 */
@Service
@Slf4j
public class NoteQueryService {

    @Resource
    private KeyValueRpcService keyValueRpcService;
    @Resource
    private NoteDOMapper noteDOMapper;
    @Resource
    private UserRpcService userRpcService;
    @Resource
    private RedisTemplate<String, String> redisTemplate;
    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;
    @Resource(name = "noteDetailExecutor")
    private ThreadPoolTaskExecutor noteDetailExecutor;
    @Resource
    private NoteLikeDOMapper noteLikeDOMapper;
    @Resource
    private NoteCollectionDOMapper noteCollectionDOMapper;
    @Resource
    private CountRpcService countRpcService;
    @Resource
    private NoteDetailCacheManager noteDetailCacheManager;
    @Resource
    private NoteLikeFilterHelper noteLikeFilterHelper;

    /**
     * 查询方式开关（压测用，配置项：noteflow.note.parallel）
     * true  - CompletableFuture 并行调用用户服务、KV 服务（默认）
     * false - 串行：先查用户，再查正文（对照基准）
     */
    @Value("${noteflow.note.parallel:true}")
    private boolean parallelQuery;

    @SneakyThrows
    public Response<FindNoteDetailRspVO> findNoteDetail(FindNoteDetailReqDTO findNoteDetailReqDTO) {
        // 查询的笔记 ID
        Long noteId = findNoteDetailReqDTO.getId();
        // 当前登录用户
        Long userId = LoginUserContextHolder.getUserId();

        // 通过两级缓存管理器查询（包含 Caffeine L1 + Redis L2、空值防穿透、SingleFlight + Redis 互斥锁防击穿）
        FindNoteDetailRspVO findNoteDetailRspVO = noteDetailCacheManager.getOrLoad(
                noteId, () -> loadNoteDetailFromSource(noteId));

        // 可见性校验（放在缓存返回之后统一校验，避免并发回源时不同用户的可见性互相影响）
        checkNoteVisibleFromVO(userId, findNoteDetailRspVO);
        return Response.success(findNoteDetailRspVO);
    }

    /**
     * 缓存未命中时回源查询笔记详情（MySQL 元数据 + 用户服务 RPC + KV 正文 RPC）
     */
    @SneakyThrows
    private FindNoteDetailRspVO loadNoteDetailFromSource(Long noteId) {
        // 若 Redis 缓存中获取不到，则走数据库查询
        // 查询笔记
        LambdaQueryWrapper<NoteDO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(NoteDO::getStatus, NoteStatusEnum.NORMAL.getCode());
        queryWrapper.eq(NoteDO::getId, noteId);
        NoteDO noteDO = noteDOMapper.selectOne(queryWrapper);

        // 若该笔记不存在，交由缓存管理器写入短 TTL 空值并抛出业务异常
        if (Objects.isNull(noteDO)) {
            return null;
        }

        // 查询方式开关：并行 / 串行（压测对照用）
        // 笔记创建者 ID
        Long creatorId = noteDO.getCreatorId();
        // 笔记正文是否非空
        boolean hasContent = Objects.equals(noteDO.getIsContentEmpty(), Boolean.FALSE);

        if (parallelQuery) {
            // RPC: 异步调用用户服务，获取笔记创建者信息（使用独立的详情并行线程池，避免与旁路异步任务争抢）
            CompletableFuture<FindUserByIdRspVO> userResultFuture = CompletableFuture.supplyAsync(
                    () -> userRpcService.findById(creatorId), noteDetailExecutor);

            // RPC: 异步调用 KV 存储服务，获取笔记内容
            CompletableFuture<String> contentResultFuture = CompletableFuture.completedFuture(null);
            if (hasContent) {
                contentResultFuture = CompletableFuture.supplyAsync(
                        () -> keyValueRpcService.findNoteContent(noteDO.getContentUuid()), noteDetailExecutor);
            }
            CompletableFuture<String> finalContentResultFuture = contentResultFuture;

            // 等待两个任务都完成后，合并结果
            return CompletableFuture
                    .allOf(userResultFuture, contentResultFuture)
                    .thenApply(s -> buildNoteDetailRspVO(noteDO,
                            userResultFuture.join(), finalContentResultFuture.join()))
                    .get();
        } else {
            // 串行：先查用户信息，再查笔记正文，两次 RPC 首尾相接
            FindUserByIdRspVO findUserByIdRspVO = userRpcService.findById(creatorId);
            String content = hasContent ? keyValueRpcService.findNoteContent(noteDO.getContentUuid()) : null;
            return buildNoteDetailRspVO(noteDO, findUserByIdRspVO, content);
        }
    }

    /**
     * 删除本地笔记缓存
     * @param noteId
     */
    public void deleteNoteLocalCache(Long noteId) {
        noteDetailCacheManager.invalidateLocalCache(noteId);
    }

    /**
     * 查询笔记是否被点赞和收藏的接口
     * @param findNoteIsLikedAndCollectedReqDTO
     * @return
     */
    public Response<FindNoteIsLikedAndCollectedRspVO> isLikedAndCollectedData(FindNoteIsLikedAndCollectedReqDTO findNoteIsLikedAndCollectedReqDTO) {
        Long noteId = findNoteIsLikedAndCollectedReqDTO.getNoteId();

        // 已登录的用户 ID
        Long currUserId = LoginUserContextHolder.getUserId();

        // 默认未点赞、未收藏
        boolean isLiked = false;
        boolean isCollected = false;

        // 若当前用户已登录
        if (Objects.nonNull((currUserId))) {
            // 1. 校验是否点赞
            isLiked = checkNoteIsLiked(noteId, currUserId);

            // 2. 校验是否收藏
            isCollected = checkNoteIsCollected(noteId, currUserId);
        }

        return Response.success(FindNoteIsLikedAndCollectedRspVO.builder()
                .noteId(noteId)
                .isLiked(isLiked)
                .isCollected(isCollected)
                .build());
    }

    /**
     * 用户主页 - 查询已发布的笔记列表
     * @param findPublishedNoteListReqDTO
     * @return
     */
    public Response<FindPublishedNoteListRspVO> findPublishedNoteList(FindPublishedNoteListReqDTO findPublishedNoteListReqDTO) {
        // 目标用户ID
        Long userId = findPublishedNoteListReqDTO.getUserId();
        // 游标
        Long cursor = findPublishedNoteListReqDTO.getCursor();
        // 判断是否为作者本人查询：本人可看到私密笔记，且绝不读写共享的公开列表 Redis 缓存，防止隐私泄露
        Long loginUserId = LoginUserContextHolder.getUserId();
        boolean isAuthor = Objects.nonNull(loginUserId) && Objects.equals(loginUserId, userId);

        // 优先查询缓存（仅他人/游客查第一页走公开缓存）
        // 构建 Redis Key
        String publishedNoteListRedisKey = RedisKeyConstants.buildPublishedNoteListKey(userId);
        // 若非作者本人且游标为空，表示查询的是公开列表第一页
        if (!isAuthor && Objects.isNull(cursor)) {
            String publishedNoteListJson = redisTemplate.opsForValue().get(publishedNoteListRedisKey);
            if(StringUtils.isNotBlank(publishedNoteListJson)){
                try {
                    log.info("## 已发布笔记列表命中了 Redis 缓存...");
                    // Json 字符串转 VO 集合
                    List<NoteItemRspVO> noteItemRspVOS = JsonUtils.parseList(publishedNoteListJson, NoteItemRspVO.class);
                    // 按笔记 ID 降序，最新发布的笔记排最前面 sorted里(a, b) -> a.getNoteId().compareTo(b.getNoteId())等价于Comparator.comparing(NoteItemRspVO::getNoteId)
                    List<NoteItemRspVO> sortedList = noteItemRspVOS.stream().sorted(Comparator.comparing(NoteItemRspVO::getNoteId).reversed()).toList();

                    // 过滤出最早发布的笔记 ID，充当下一页的游标 min里(a, b) -> a.compareTo(b)而Long中的compareTo方法刚好就对应了a.compareTo(b)
                    Optional<Long> earliestNoteId = noteItemRspVOS.stream().map(NoteItemRspVO::getNoteId).min(Long::compareTo);

                    // 如果是博主本人，需要调用计数服务，获取最新的点赞数据
                    getAndSetLatestLikeTotalIfAuthor(userId, sortedList);

                    // 批量获取笔记的点赞状态
                    batchGetAndSetNoteIsLiked(sortedList);

                    FindPublishedNoteListRspVO findPublishedNoteListRspVO = FindPublishedNoteListRspVO.builder()
                            .notes(sortedList)
                            .nextCursor(earliestNoteId.orElse(null))
                            .build();
                    return Response.success(findPublishedNoteListRspVO);
                } catch (Exception e) {
                    log.error("", e);
                }
            }
        }

        // 缓存无（或作者本人查询），则查询数据库
        List<NoteDO> noteDOS = noteDOMapper.selectPublishedNoteListByUserIdAndCursor(userId, cursor, isAuthor);

        // 返参 VO
        FindPublishedNoteListRspVO findPublishedNoteListRspVO = null;
        if (CollUtil.isNotEmpty(noteDOS)) {
            // DO 转 VO
            List<NoteItemRspVO> noteVOS = noteDOS.stream()
                    .map(noteDO -> {
                        // 获取封面图片
                        String cover = StringUtils.isNotBlank(noteDO.getImgUris()) ?
                                StringUtils.split(noteDO.getImgUris(), ",")[0] : null;

                        NoteItemRspVO noteItemRspVO = NoteItemRspVO.builder()
                                .noteId(noteDO.getId())
                                .type(noteDO.getType())
                                .creatorId(noteDO.getCreatorId())
                                .cover(cover)
                                .videoUri(noteDO.getVideoUri())
                                .title(noteDO.getTitle())
                                .visible(noteDO.getVisible())
                                .isLiked(false)// 默认为未点赞状态
                                .build();
                        return noteItemRspVO;
                    }).toList();


            //  多线程异步工具类 同时异步并行调用 2 个远程服务
            CompletableFuture<FindUserByIdRspVO> userFuture = CompletableFuture.supplyAsync(() -> {//开启一个有返回值的异步任务 用自定义线程池
                // 从笔记里拿发布者 ID
                Optional<Long> creatorIdOptional = noteDOS.stream().map(NoteDO::getCreatorId).findAny();//Optional包装类，用来防止空指针 里面可能有值，也可能没有
                // Feign 调用用户服务，获取博主的用户头像、昵称
                return userRpcService.findById(creatorIdOptional.get());
            }, threadPoolTaskExecutor);

            CompletableFuture<List<FindNoteCountsByIdRspVO>> noteCountFuture = CompletableFuture.supplyAsync(() -> {
                // 拿所有笔记 ID
                List<Long> noteIds = noteDOS.stream().map(NoteDO::getId).toList();
                // Feign 调用计数服务，批量获取笔记点赞数
                return countRpcService.findByNoteIds(noteIds);
            }, threadPoolTaskExecutor);

            // 等待所有任务完成，并合并结果
            CompletableFuture.allOf(userFuture, noteCountFuture).join();

            try {
                // 获取 Future 返回结果
                FindUserByIdRspVO findUserByIdRspVO = userFuture.get();
                List<FindNoteCountsByIdRspVO> findNoteCountsByIdRspVOS = noteCountFuture.get();

                if (Objects.nonNull(findUserByIdRspVO)) {
                    // 循环 VO 集合，分别设置头像、昵称
                    noteVOS.forEach(noteItemRspVO -> {
                        noteItemRspVO.setAvatar(findUserByIdRspVO.getAvatar());// 拿到用户信息
                        noteItemRspVO.setNickname(findUserByIdRspVO.getNickName());// 拿到点赞数
                    });
                }

                // 设置笔记的点赞量
                setVOListLikeTotal(noteVOS, findNoteCountsByIdRspVOS);

            } catch (Exception e) {
                log.error("## 并发调用错误: ", e);
            }


            // 过滤出最早发布的笔记 ID，充当下一页的游标
            Optional<Long> earliestNoteId = noteDOS.stream().map(NoteDO::getId).min(Long::compareTo);

            // 仅非作者本人查询第一页时，将公开笔记同步到共享 Redis 缓存（先序列化写入缓存，再填充当前登录用户点赞态）
            if (!isAuthor && Objects.isNull(cursor)) {
                syncFirstPagePublishedNoteList2Redis(noteVOS, publishedNoteListRedisKey);
            }

            // 批量获取当前登录用户对笔记的点赞状态
            batchGetAndSetNoteIsLiked(noteVOS);

            // 构建返回结果：笔记列表 + 下一页游标（最早的ID = 下一页开始位置）
            findPublishedNoteListRspVO = FindPublishedNoteListRspVO.builder()
                    .notes(noteVOS)
                    .nextCursor(earliestNoteId.orElse(null))
                    .build();
        }

        return Response.success(findPublishedNoteListRspVO);
    }

    /**
     * 用户主页 - 查询收藏的笔记列表（游标分页，基于 t_note_collection.id 降序）
     */
    public Response<FindPublishedNoteListRspVO> findCollectedNoteList(FindPublishedNoteListReqDTO reqDTO) {
        Long userId = reqDTO.getUserId();
        Long cursor = reqDTO.getCursor();
        Long loginUserId = LoginUserContextHolder.getUserId();

        List<NoteCursorItemDO> rows = noteCollectionDOMapper.selectCollectedNoteListByUserIdAndCursor(userId, cursor, loginUserId);
        return Response.success(buildCursorNoteListRsp(rows));
    }

    /**
     * 用户主页 - 查询赞过的笔记列表（游标分页，基于 t_note_like.id 降序）
     */
    public Response<FindPublishedNoteListRspVO> findLikedNoteList(FindPublishedNoteListReqDTO reqDTO) {
        Long userId = reqDTO.getUserId();
        Long cursor = reqDTO.getCursor();
        Long loginUserId = LoginUserContextHolder.getUserId();

        List<NoteCursorItemDO> rows = noteLikeDOMapper.selectLikedNoteListByUserIdAndCursor(userId, cursor, loginUserId);
        return Response.success(buildCursorNoteListRsp(rows));
    }

    /**
     * 将收藏/赞过游标分页结果并行补齐多作者信息、笔记点赞量与当前登录用户点赞态
     */
    private FindPublishedNoteListRspVO buildCursorNoteListRsp(List<NoteCursorItemDO> rows) {
        if (CollUtil.isEmpty(rows)) {
            return FindPublishedNoteListRspVO.builder()
                    .notes(Collections.emptyList())
                    .nextCursor(null)
                    .build();
        }

        List<NoteItemRspVO> noteVOS = rows.stream()
                .map(row -> {
                    String cover = StringUtils.isNotBlank(row.getImgUris())
                            ? StringUtils.split(row.getImgUris(), ",")[0] : null;
                    return NoteItemRspVO.builder()
                            .noteId(row.getId())
                            .type(row.getType())
                            .creatorId(row.getCreatorId())
                            .cover(cover)
                            .videoUri(row.getVideoUri())
                            .title(row.getTitle())
                            .visible(row.getVisible())
                            .isLiked(false)
                            .likeTotal("0")
                            .build();
                })
                .toList();

        List<Long> creatorIds = rows.stream()
                .map(NoteCursorItemDO::getCreatorId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<Long> noteIds = rows.stream()
                .map(NoteCursorItemDO::getId)
                .filter(Objects::nonNull)
                .toList();

        CompletableFuture<List<FindUserByIdRspVO>> usersFuture = CompletableFuture.supplyAsync(
                () -> userRpcService.findByIds(creatorIds), threadPoolTaskExecutor);
        CompletableFuture<List<FindNoteCountsByIdRspVO>> noteCountsFuture = CompletableFuture.supplyAsync(
                () -> countRpcService.findByNoteIds(noteIds), threadPoolTaskExecutor);

        CompletableFuture.allOf(usersFuture, noteCountsFuture).join();

        try {
            List<FindUserByIdRspVO> users = usersFuture.get();
            if (CollUtil.isNotEmpty(users)) {
                Map<Long, FindUserByIdRspVO> userMap = users.stream()
                        .filter(u -> Objects.nonNull(u.getId()))
                        .collect(Collectors.toMap(FindUserByIdRspVO::getId, u -> u, (a, b) -> a));
                noteVOS.forEach(vo -> {
                    FindUserByIdRspVO author = userMap.get(vo.getCreatorId());
                    if (Objects.nonNull(author)) {
                        vo.setAvatar(author.getAvatar());
                        vo.setNickname(author.getNickName());
                    }
                });
            }

            setVOListLikeTotal(noteVOS, noteCountsFuture.get());
        } catch (Exception e) {
            log.error("## 收藏/赞过列表并行聚合用户与计数异常: ", e);
        }

        // 填充当前登录用户对本页笔记的点赞态
        batchGetAndSetNoteIsLiked(noteVOS);

        // 满一页（20 条）时才下发下一页游标，避免前端末页多发一次空请求
        Long nextCursor = rows.size() >= 20
                ? rows.stream().map(NoteCursorItemDO::getCursorId).filter(Objects::nonNull).min(Long::compareTo).orElse(null)
                : null;

        return FindPublishedNoteListRspVO.builder()
                .notes(noteVOS)
                .nextCursor(nextCursor)
                .build();
    }

    /**
     * 批量获取笔记的点赞状态
     * @param noteItemRspVOS
     */
    private void batchGetAndSetNoteIsLiked(List<NoteItemRspVO> noteItemRspVOS) {
        // 当前登录用户的 ID
        Long loginUserId = LoginUserContextHolder.getUserId();

        // 若用户未登录，直接返回，所有笔记默认为未点赞
        if (Objects.isNull(loginUserId)) {
            return;
        }

        // 提取所有需要获取点赞状态的笔记 ID
        List<Long> noteIds = noteItemRspVOS.stream().map(NoteItemRspVO::getNoteId).toList();

        if (CollUtil.isEmpty(noteIds)) {
            return;
        }

        // 点赞状态过滤器 Key（Bloom / Roaring Bitmap 由配置 like-check 决定）
        String userNoteLikeFilterKey = noteLikeFilterHelper.buildUserNoteLikeFilterKey(loginUserId);
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource(noteLikeFilterHelper.likeBatchGetLuaPath())));
        // 返回值类型
        script.setResultType(List.class);
        // 执行 Lua 脚本，拿到返回结果
        List<Long> results = redisTemplate.execute(script, Collections.singletonList(userNoteLikeFilterKey), noteIds.toArray());

        if (CollUtil.isEmpty(results)) {
            log.error("## 批量查询笔记点赞状态返回结果为空");
            return;
        }

        // 若 Redis 中缓存不存在，下标 0 存放的标识为 -1
        Long firstResult = results.get(0);

        // 若 布隆过滤器 不存在
        if (Objects.equals(firstResult, NoteLikeLuaResultEnum.NOT_EXIST.getCode())) {
            // 从数据库查询 已经点赞记录
            List<NoteLikeDO> noteLikeDOS = noteLikeDOMapper.selectByUserIdAndNoteIds(loginUserId, noteIds);

            // DO 转 Map，key 为笔记 ID
            Map<Long, NoteLikeDO> noteLikeDOMap = Maps.newHashMap();
            if (CollUtil.isNotEmpty(noteLikeDOS)) {
                noteLikeDOMap = noteLikeDOS.stream()
                        .collect(Collectors.toMap(NoteLikeDO::getNoteId, noteLikeDO -> noteLikeDO));
            }

            // 需要获取点赞状态的笔记 查询到已经有点赞记录 则设置每篇笔记的点赞状态
            Map<Long, NoteLikeDO> finalNoteLikeDOMap = noteLikeDOMap;
            noteItemRspVOS.forEach(noteItemRspVO -> {
                Long currNoteId = noteItemRspVO.getNoteId();
                if (finalNoteLikeDOMap.containsKey(currNoteId)) {
                    noteItemRspVO.setIsLiked(true);
                }
            });

            // 异步初始化布隆过滤器
            threadPoolTaskExecutor.submit(() -> {
                // 保底1天 + 随机秒数
                long expireSeconds = 60 * 60 * 24 + RandomUtil.randomInt(60 * 60 * 24);
                noteLikeFilterHelper.batchAddNoteLike2FilterAndExpire(loginUserId, expireSeconds, userNoteLikeFilterKey);
            });

            return;
        }

        // 布隆过滤器存在，根据返回结果设置点赞状态
        // results[0] 是布隆过滤器存在标识（此时为 NOTE_LIKED 或其他非 -1 的值）
        // results[1] ~ results[n] 对应每篇笔记的点赞状态：1 表示可能已点赞，0 表示一定未点赞
        Map<Long, Boolean> noteLikeStatusMap = Maps.newHashMap();
        List<Long> needDbCheckNoteIds = Lists.newArrayList();

        // 遍历每一个笔记的点赞状态
        for (int i = 1; i < results.size(); i++) {
            Long noteId = noteIds.get(i - 1);
            Long status = results.get(i);

            if (status == 1) {
                // 布隆过滤器判断可能已点赞，需要进一步确认
                needDbCheckNoteIds.add(noteId);
                // 先标记为"待确认"（先用布隆结果）
                noteLikeStatusMap.put(noteId, true);
            } else {
                // 布隆过滤器判断一定未点赞（绝对正确）
                noteLikeStatusMap.put(noteId, false);
            }
        }

        // 对于布隆过滤器判断"可能已点赞"的笔记，需要去 ZSet 和数据库做二次确认
        if (CollUtil.isNotEmpty(needDbCheckNoteIds)) {
            // 用户点赞列表 ZSet Key
            String userNoteLikeZSetKey = RedisKeyConstants.buildUserNoteLikeZSetKey(loginUserId);

            // 批量获取 ZSet 中的分数
            List<Double> scores = redisTemplate.opsForZSet()
                    .score(userNoteLikeZSetKey, needDbCheckNoteIds.toArray());

            // 记录 ZSet 中不存在的笔记 ID（需要查数据库）
            List<Long> notInZSetNoteIds = Lists.newArrayList();

            for (int i = 0; i < needDbCheckNoteIds.size(); i++) {
                Long noteId = needDbCheckNoteIds.get(i);
                Double score = (scores != null && i < scores.size()) ? scores.get(i) : null;

                if (score != null) {
                    // ZSet 中存在，确认已点赞
                    noteLikeStatusMap.put(noteId, true);
                } else {
                    // ZSet 中不存在，需要查数据库
                    notInZSetNoteIds.add(noteId);
                    // 暂时标记为未点赞
                    noteLikeStatusMap.put(noteId, false);
                }
            }

            // 对 ZSet 中不存在的笔记，查数据库最终确认
            if (CollUtil.isNotEmpty(notInZSetNoteIds)) {
                List<NoteLikeDO> dbNoteLikeDOS = noteLikeDOMapper.selectByUserIdAndNoteIds(loginUserId, notInZSetNoteIds);

                if (CollUtil.isNotEmpty(dbNoteLikeDOS)) {
                    Set<Long> dbLikedNoteIds = dbNoteLikeDOS.stream()
                            .map(NoteLikeDO::getNoteId)
                            .collect(Collectors.toSet());

                    // 更新点赞状态
                    dbLikedNoteIds.forEach(noteId -> noteLikeStatusMap.put(noteId, true));

                    // 数据库有记录但 ZSet 中没有，说明 ZSet 可能过期，异步重新初始化 ZSet
                    threadPoolTaskExecutor.submit(() -> {
                        noteLikeFilterHelper.asynInitUserNoteLikesZSet(loginUserId, userNoteLikeZSetKey);
                    });
                }
            }
        }

        // 最终设置每篇笔记的点赞状态
        noteItemRspVOS.forEach(noteItemRspVO -> {
            Long currNoteId = noteItemRspVO.getNoteId();
            Boolean isLiked = noteLikeStatusMap.getOrDefault(currNoteId, false);
            noteItemRspVO.setIsLiked(isLiked);
        });
    }

    /**
     * 如果是博主本人，需要调用计数服务，获取最新的点赞数据
     * @param userId
     * @param sortedList
     */
    private void getAndSetLatestLikeTotalIfAuthor(Long userId, List<NoteItemRspVO> sortedList) {
        Long loginUserId = LoginUserContextHolder.getUserId();
        if(Objects.nonNull(loginUserId)&&Objects.equals(loginUserId, userId)){
            List<Long> noteIds = sortedList.stream().map(NoteItemRspVO::getNoteId).toList();
            List<FindNoteCountsByIdRspVO> findNoteCountsByIdRspVOS = countRpcService.findByNoteIds(noteIds);

            setVOListLikeTotal(sortedList, findNoteCountsByIdRspVOS);
        }
    }

    /**
     * 设置 VO 集合中每篇笔记的点赞量
     * @param noteItemRspVOS
     * @param findNoteCountsByIdRspVOS
     */
    private void setVOListLikeTotal(List<NoteItemRspVO> noteItemRspVOS, List<FindNoteCountsByIdRspVO> findNoteCountsByIdRspVOS) {
        if(CollUtil.isNotEmpty(findNoteCountsByIdRspVOS)){
            // DTO 集合转 Map
            Map<Long, FindNoteCountsByIdRspVO> noteIdAndVOMap = findNoteCountsByIdRspVOS.stream()
                    .collect(Collectors.toMap(FindNoteCountsByIdRspVO::getNoteId, dto -> dto));

            // 循环设置 VO 集合，设置每篇笔记的点赞量
            noteItemRspVOS.forEach(noteItemRspVO -> {
                Long currNoteId = noteItemRspVO.getNoteId();
                FindNoteCountsByIdRspVO findNoteCountsByIdRspDTO = noteIdAndVOMap.get(currNoteId);
                noteItemRspVO.setLikeTotal((Objects.nonNull(findNoteCountsByIdRspDTO) && Objects.nonNull(findNoteCountsByIdRspDTO.getLikeTotal())) ?
                        NumberUtils.formatNumberString(findNoteCountsByIdRspDTO.getLikeTotal()) : "0");
            });
        }
    }

    /**
     * 同步第一页已发布笔记到 Redis
     * @param noteVOS
     * @param publishedNoteListRedisKey
     */
    private void syncFirstPagePublishedNoteList2Redis(List<NoteItemRspVO> noteVOS, String publishedNoteListRedisKey) {
        if (CollUtil.isEmpty(noteVOS)) return;
        // 先在当前线程序列化，避免后续填充当前登录用户点赞态与异步线程产生竞态
        String noteVOsJson = JsonUtils.toJsonString(noteVOS);
        // 异步同步缓存
        threadPoolTaskExecutor.submit(() -> {
            // 过期时间，一小时以内（保底30分钟+随机秒数）
            long expireSeconds = 60*30 + RandomUtil.randomInt(60*30);
            redisTemplate.opsForValue()
                    .set(publishedNoteListRedisKey, noteVOsJson, expireSeconds, TimeUnit.SECONDS);
        });
    }

    /**
     * 校验当前用户是否收藏笔记
     * @param noteId
     * @param currUserId
     * @return
     */
    private boolean checkNoteIsCollected(Long noteId, Long currUserId) {
        // 是否收藏
        boolean isCollected = false;

        // 布隆过滤器 Key
        String bloomUserNoteCollectListKey = RedisKeyConstants.buildBloomUserNoteCollectListKey(currUserId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/bloom_note_collect_only_check.lua")));
        // 返回值类型
        script.setResultType(Long.class);

        // 执行 Lua 脚本，拿到返回结果
        Long result = redisTemplate.execute(script, Collections.singletonList(bloomUserNoteCollectListKey), noteId);

        NoteCollectLuaResultEnum noteCollectLuaResultEnum = NoteCollectLuaResultEnum.valueOf(result);

        String userNoteCollectZSetKey = RedisKeyConstants.buildUserNoteCollectZSetKey(currUserId);

        switch (noteCollectLuaResultEnum) {
            // Redis 中布隆过滤器不存在
            case NOT_EXIST -> {
                // 从数据库中校验笔记是否被收藏，并异步初始化布隆过滤器，设置过期时间
                LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.eq(NoteCollectionDO::getUserId, currUserId)
                        .eq(NoteCollectionDO::getNoteId, noteId)
                        .eq(NoteCollectionDO::getStatus, 1)
                        .last("limit 1");
                Long count = noteCollectionDOMapper.selectCount(queryWrapper);

                // 保底1天+随机秒数
                long expireSeconds = 60 * 60 * 24 + RandomUtil.randomInt(60 * 60 * 24);

                // 目标笔记已经被收藏
                if (count > 0) {
                    // 异步初始化布隆过滤器
                    threadPoolTaskExecutor.submit(() -> {
                        noteLikeFilterHelper.batchAddNoteCollect2BloomAndExpire(currUserId, expireSeconds, bloomUserNoteCollectListKey);
                    });
                    isCollected = true;
                } else {
                    // 若目标笔记未被收藏，查询当前用户是否有收藏其他笔记，有则同步初始化布隆过滤器
                    noteLikeFilterHelper.batchAddNoteCollect2BloomAndExpire(currUserId, expireSeconds, bloomUserNoteCollectListKey);
                }

            }

            // 目标笔记已经被收藏 (可能存在误判，需要进一步确认)
            case NOTE_COLLECTED -> {

                // 校验 ZSet 列表中是否包含被收藏的笔记ID
                Double score = redisTemplate.opsForZSet().score(userNoteCollectZSetKey, noteId);

                if (Objects.nonNull(score)) {
                    isCollected = true;
                } else {
                    // 若 Score 为空，则表示 ZSet 收藏列表中不存在，查询数据库校验
                    LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
                    queryWrapper.eq(NoteCollectionDO::getUserId, currUserId)
                            .eq(NoteCollectionDO::getNoteId, noteId)
                            .eq(NoteCollectionDO::getStatus, 1)
                            .last("limit 1");
                    Long count = noteCollectionDOMapper.selectCount(queryWrapper);
                    if (count > 0) {
                        // 数据库里面有收藏记录，所以 Redis 中 ZSet 已过期被删除，需要重新异步初始化 ZSet
                        noteLikeFilterHelper.asynInitUserNoteCollectsZSet(currUserId, userNoteCollectZSetKey);
                        isCollected = true;
                    }
                }
            }
        }

        return isCollected;
    }

    /**
     * 校验当前用户是否点赞笔记
     * @param noteId
     * @param currUserId
     * @return
     */
    private boolean checkNoteIsLiked(Long noteId, Long currUserId) {
        // 是否点赞
        boolean isLiked = false;

        // 点赞状态过滤器 Key（Bloom / Roaring Bitmap 由配置 like-check 决定）
        String userNoteLikeFilterKey = noteLikeFilterHelper.buildUserNoteLikeFilterKey(currUserId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource(noteLikeFilterHelper.likeOnlyCheckLuaPath())));
        // 返回值类型
        script.setResultType(Long.class);

        // 执行 Lua 脚本，拿到返回结果
        Long result = redisTemplate.execute(script, Collections.singletonList(userNoteLikeFilterKey), noteId);

        NoteLikeLuaResultEnum noteLikeLuaResultEnum = NoteLikeLuaResultEnum.valueOf(result);

        // 用户点赞列表 ZSet Key
        String userNoteLikeZSetKey = RedisKeyConstants.buildUserNoteLikeZSetKey(currUserId);

        switch (noteLikeLuaResultEnum) {
            // Redis 中布隆过滤器不存在（因为正常点赞首先添加到布隆过滤器）
            case NOT_EXIST -> {//说明肯定没点赞过
                LambdaQueryWrapper<NoteLikeDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.eq(NoteLikeDO::getUserId, currUserId)
                        .eq(NoteLikeDO::getNoteId, noteId)
                        .eq(NoteLikeDO::getStatus, 1)
                        .last("limit 1");
                //查询数据库确认
                Long count = noteLikeDOMapper.selectCount(queryWrapper);

                // 保底1天+随机秒数
                long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);

                // 目标笔记已经被点赞
                if (count > 0) {
                    // 数据库有记录，说明布隆过滤器过期了
                    // 异步重新初始化布隆过滤器 不阻塞用户响应
                    threadPoolTaskExecutor.submit(() ->
                            noteLikeFilterHelper.batchAddNoteLike2FilterAndExpire(currUserId, expireSeconds, userNoteLikeFilterKey));
                    isLiked = true;
                } else {
                    // 若目标笔记未被点赞，查询当前用户是否有点赞其他笔记，有则同步初始化布隆过滤器
                    noteLikeFilterHelper.batchAddNoteLike2FilterAndExpire(currUserId, expireSeconds, userNoteLikeFilterKey);
                }

            }
            // 目标笔记已经被点赞 (可能存在误判，需要进一步确认)布隆过滤器不支持删除取消点赞但还在
            case NOTE_LIKED -> {//说明可能点赞过
                // 校验 ZSet 列表中是否包含被点赞的笔记ID

                // 获取指定 noteId 在 ZSet 中的分数
                Double score = redisTemplate.opsForZSet().score(userNoteLikeZSetKey, noteId);
                // 如果 score 不为 null，说明确实已点赞，直接返回无需穿透 DB
                if (Objects.nonNull(score)) {
                    isLiked = true;
                } else {
                    // 若 Score 为空，则表示 ZSet 点赞列表中不存在 可能是布隆过滤器误判，实际未点赞
                    //查询数据库校验
                    LambdaQueryWrapper<NoteLikeDO> queryWrapper = new LambdaQueryWrapper<>();
                    queryWrapper.eq(NoteLikeDO::getUserId, currUserId)
                            .eq(NoteLikeDO::getNoteId, noteId)
                            .eq(NoteLikeDO::getStatus, 1)
                            .last("limit 1");
                    Long count = noteLikeDOMapper.selectCount(queryWrapper);

                    if (count > 0) {
                        // 数据库里面有点赞记录，而 Redis 中 ZSet 不存在，需要重新异步初始化 ZSet
                        noteLikeFilterHelper.asynInitUserNoteLikesZSet(currUserId, userNoteLikeZSetKey);
                        isLiked = true;
                    }
                }
            }
        }

        return isLiked;
    }

    /**
     * 校验笔记是否存在，若存在，则获取笔记的发布者 ID
     * @param noteId
     */
    public Long checkNoteIsExistAndGetCreatorId(Long noteId) {
        // 先从本地缓存、Redis 中校验（若命中防穿透空值会直接抛出 NOTE_NOT_FOUND）
        FindNoteDetailRspVO findNoteDetailRspVO = noteDetailCacheManager.getFromCacheOnly(noteId);

        // 都不存在，再查询数据库校验是否存在
        if (Objects.isNull(findNoteDetailRspVO)) {
            LambdaQueryWrapper<NoteDO> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.select(NoteDO::getCreatorId)
                    .eq(NoteDO::getId, noteId)
                    .eq(NoteDO::getStatus, NoteStatusEnum.NORMAL.getCode());
            NoteDO noteDO = noteDOMapper.selectOne(queryWrapper);
            // 若数据库中也不存在，提示用户
            if (Objects.isNull(noteDO) || Objects.isNull(noteDO.getCreatorId())) {
                throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
            }
            Long creatorId = noteDO.getCreatorId();


            // 若数据库中存在，异步同步一下缓存
            threadPoolTaskExecutor.submit(() -> {
                FindNoteDetailReqDTO findNoteDetailReqDTO = FindNoteDetailReqDTO.builder().id(noteId).build();
                findNoteDetail(findNoteDetailReqDTO);
            });
            return creatorId;
        }
        return findNoteDetailRspVO.getCreatorId();
    }

    /**
     * 校验笔记可见性
     * @param userId
     * @param findNoteDetailRspVO
     */
    /**
     * 组装笔记详情返参
     */
    private FindNoteDetailRspVO buildNoteDetailRspVO(NoteDO noteDO, FindUserByIdRspVO findUserByIdRspVO, String content) {
        // 笔记类型
        Integer noteType = noteDO.getType();
        // 图文笔记图片链接(字符串)
        String imgUrisStr = noteDO.getImgUris();
        // 图文笔记图片链接(集合)
        List<String> imgUris = null;
        // 如果查询的是图文笔记，需要将图片链接的逗号分隔开，转换成集合
        if (Objects.equals(noteType, NoteTypeEnum.IMAGE_TEXT.getCode()) && StringUtils.isNotBlank(imgUrisStr)) {
            imgUris = List.of(imgUrisStr.split(","));
        }

        // 构建返参 VO 实体类
        return FindNoteDetailRspVO.builder()
                .id(noteDO.getId())
                .type(noteDO.getType())
                .title(noteDO.getTitle())
                .content(content)
                .imgUris(imgUris)
                .topicId(noteDO.getTopicId())
                .topicName(noteDO.getTopicName())
                .creatorId(noteDO.getCreatorId())
                .creatorName(findUserByIdRspVO.getNickName())
                .avatar(findUserByIdRspVO.getAvatar())
                .videoUri(noteDO.getVideoUri())
                .updateTime(noteDO.getUpdateTime())
                .visible(noteDO.getVisible())
                .build();
    }

    private void checkNoteVisibleFromVO(Long userId, FindNoteDetailRspVO findNoteDetailRspVO) {
        if(Objects.nonNull(findNoteDetailRspVO)){
            Integer visible = findNoteDetailRspVO.getVisible();
            checkNoteVisible(visible, userId, findNoteDetailRspVO.getCreatorId());
        }
    }

    /**
     * 校验笔记可见性
     *
     * @param visible 笔记可见性
     * @param currUserId 当前用户 ID
     * @param creatorId 笔记创建者 ID
     */
    private void checkNoteVisible(Integer visible, Long currUserId, Long creatorId){
        if(Objects.equals(visible, NoteVisibleEnum.PRIVATE.getCode())&&!Objects.equals(currUserId, creatorId)){
            // 仅自己可见, 并且访问用户为笔记创建者才能访问，非本人则抛出异常
            throw new BizException(ResponseCodeEnum.NOTE_PRIVATE);
        }
    }
}
