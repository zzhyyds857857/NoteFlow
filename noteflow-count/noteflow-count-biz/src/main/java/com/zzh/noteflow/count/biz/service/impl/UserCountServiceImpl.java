package com.zzh.noteflow.count.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.count.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.count.biz.domain.dataobject.UserCountDO;
import com.zzh.noteflow.count.biz.domain.mapper.UserCountDOMapper;
import com.zzh.noteflow.count.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.count.biz.service.UserCountService;
import com.zzh.noteflow.count.dto.FindUserCountsByIdReqDTO;
import com.zzh.noteflow.count.dto.FindUserCountsByIdsReqDTO;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @author zzh
 * @description 用户计数业务
 * @date 2021/1/27
 */
@Service
@Slf4j
public class UserCountServiceImpl implements UserCountService {
    @Resource
    private UserCountDOMapper userCountDOMapper;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;


    /**
     * 查询用户相关计数
     *
     * @param findUserCountsByIdReqDTO
     * @return
     */
    @Override
    @SentinelResource(value = "findUserCountData", blockHandler = "serviceBlockHandler")
    public Response<FindUserCountsByIdRspVO> findUserCountData(FindUserCountsByIdReqDTO findUserCountsByIdReqDTO) {
        // 目标用户 ID
        Long userId = findUserCountsByIdReqDTO.getUserId();

        FindUserCountsByIdRspVO findUserCountByIdRspVO = FindUserCountsByIdRspVO.builder()
                .userId(userId)
                .build();

        // 先从 Redis 中查询技数据
        String userCountHashKey = RedisKeyConstants.buildCountUserKey(userId);

        List<Object> counts = redisTemplate.opsForHash()
                .multiGet(userCountHashKey, List.of(
                        RedisKeyConstants.FIELD_COLLECT_TOTAL,
                        RedisKeyConstants.FIELD_FANS_TOTAL,
                        RedisKeyConstants.FIELD_NOTE_TOTAL,
                        RedisKeyConstants.FIELD_FOLLOWING_TOTAL,
                        RedisKeyConstants.FIELD_LIKE_TOTAL
                ));

        Object collectTotal = counts.get(0);
        Object fansTotal = counts.get(1);
        Object noteTotal = counts.get(2);
        Object followingTotal = counts.get(3);
        Object likeTotal = counts.get(4);

        // 若 Hash 中计数不为空，优先以其为主（实时性更高）
        findUserCountByIdRspVO.setCollectTotal(Objects.isNull(collectTotal) ? 0 : Long.parseLong(String.valueOf(collectTotal)));
        findUserCountByIdRspVO.setFansTotal(Objects.isNull(fansTotal) ? 0 : Long.parseLong(String.valueOf(fansTotal)));
        findUserCountByIdRspVO.setNoteTotal(Objects.isNull(noteTotal) ? 0 : Long.parseLong(String.valueOf(noteTotal)));
        findUserCountByIdRspVO.setFollowingTotal(Objects.isNull(followingTotal) ? 0 : Long.parseLong(String.valueOf(followingTotal)));
        findUserCountByIdRspVO.setLikeTotal(Objects.isNull(likeTotal) ? 0 : Long.parseLong(String.valueOf(likeTotal)));

        // 若 Hash 中有任何一个计数为空
        boolean isAnyNull = counts.stream().anyMatch(Objects::isNull);

        if (isAnyNull) {
            // 从数据库查询该用户的计数
            UserCountDO userCountDO = userCountDOMapper.selectByUserId(userId);

            // 判断 Redis 中对应计数，若为空，则使用 DO 中的计数
            if (Objects.nonNull(userCountDO) && Objects.isNull(collectTotal)) {
                findUserCountByIdRspVO.setCollectTotal(userCountDO.getCollectTotal());
            }
            if (Objects.nonNull(userCountDO) && Objects.isNull(fansTotal)) {
                findUserCountByIdRspVO.setFansTotal(userCountDO.getFansTotal());
            }
            if (Objects.nonNull(userCountDO) && Objects.isNull(noteTotal)) {
                findUserCountByIdRspVO.setNoteTotal(userCountDO.getNoteTotal());
            }
            if (Objects.nonNull(userCountDO) && Objects.isNull(followingTotal)) {
                findUserCountByIdRspVO.setFollowingTotal(userCountDO.getFollowingTotal());
            }
            if (Objects.nonNull(userCountDO) && Objects.isNull(likeTotal)) {
                findUserCountByIdRspVO.setLikeTotal(userCountDO.getLikeTotal());
            }

            // 异步同步到 Redis 缓存中, 以便下次查询能够命中缓存
            syncHashCount2Redis(userCountHashKey, userCountDO, collectTotal, fansTotal, noteTotal, followingTotal, likeTotal);
        }

        return Response.success(findUserCountByIdRspVO);
    }

    /**
     * 批量查询用户相关计数
     *
     * @param findUserCountsByIdsReqDTO
     * @return
     */
    @Override
    public Response<List<FindUserCountsByIdRspVO>> findUsersCountData(FindUserCountsByIdsReqDTO findUserCountsByIdsReqDTO) {
        List<Long> userIds = findUserCountsByIdsReqDTO.getUserIds();
        if (CollUtil.isEmpty(userIds)) {
            return Response.success(Collections.emptyList());
        }

        List<String> hashKeys = userIds.stream()
                .map(RedisKeyConstants::buildCountUserKey)
                .toList();

        List<Object> countHashes = redisTemplate.executePipelined(new SessionCallback<>() {
            @Override
            public Object execute(RedisOperations operations) {
                for (String hashKey : hashKeys) {
                    operations.opsForHash().multiGet(hashKey, List.of(
                            RedisKeyConstants.FIELD_COLLECT_TOTAL,
                            RedisKeyConstants.FIELD_FANS_TOTAL,
                            RedisKeyConstants.FIELD_NOTE_TOTAL,
                            RedisKeyConstants.FIELD_FOLLOWING_TOTAL,
                            RedisKeyConstants.FIELD_LIKE_TOTAL
                    ));
                }
                return null;
            }
        });

        List<FindUserCountsByIdRspVO> rspVOS = Lists.newArrayListWithExpectedSize(userIds.size());
        List<Long> userIdsNeedQuery = Lists.newArrayList();

        for (int i = 0; i < userIds.size(); i++) {
            Long currUserId = userIds.get(i);
            List<?> currHash = (CollUtil.isNotEmpty(countHashes) && i < countHashes.size() && countHashes.get(i) instanceof List<?> list)
                    ? list : Collections.emptyList();

            Long collectTotal = parseLongOrNull(currHash, 0);
            Long fansTotal = parseLongOrNull(currHash, 1);
            Long noteTotal = parseLongOrNull(currHash, 2);
            Long followingTotal = parseLongOrNull(currHash, 3);
            Long likeTotal = parseLongOrNull(currHash, 4);

            if (Objects.isNull(collectTotal) || Objects.isNull(fansTotal) || Objects.isNull(noteTotal)
                    || Objects.isNull(followingTotal) || Objects.isNull(likeTotal)) {
                userIdsNeedQuery.add(currUserId);
            }

            rspVOS.add(FindUserCountsByIdRspVO.builder()
                    .userId(currUserId)
                    .collectTotal(collectTotal)
                    .fansTotal(fansTotal)
                    .noteTotal(noteTotal)
                    .followingTotal(followingTotal)
                    .likeTotal(likeTotal)
                    .build());
        }

        if (CollUtil.isEmpty(userIdsNeedQuery)) {
            return Response.success(rspVOS);
        }

        List<UserCountDO> userCountDOS = userCountDOMapper.selectByUserIds(userIdsNeedQuery);
        Map<Long, UserCountDO> userIdAndDOMap = CollUtil.isEmpty(userCountDOS)
                ? Collections.emptyMap()
                : userCountDOS.stream().collect(Collectors.toMap(UserCountDO::getUserId, d -> d, (a, b) -> a));

        // 异步回填缺失的 Redis Hash 字段（先准备待回填数据，避免并发读取修改中的 VO）
        Map<String, Map<String, Long>> redisBackfillMap = Maps.newHashMap();
        for (FindUserCountsByIdRspVO rspVO : rspVOS) {
            Long uid = rspVO.getUserId();
            UserCountDO countDO = userIdAndDOMap.get(uid);
            Map<String, Long> missingFields = Maps.newHashMap();

            if (Objects.isNull(rspVO.getCollectTotal())) {
                long val = (Objects.nonNull(countDO) && Objects.nonNull(countDO.getCollectTotal())) ? countDO.getCollectTotal() : 0L;
                rspVO.setCollectTotal(val);
                if (Objects.nonNull(countDO)) missingFields.put(RedisKeyConstants.FIELD_COLLECT_TOTAL, val);
            }
            if (Objects.isNull(rspVO.getFansTotal())) {
                long val = (Objects.nonNull(countDO) && Objects.nonNull(countDO.getFansTotal())) ? countDO.getFansTotal() : 0L;
                rspVO.setFansTotal(val);
                if (Objects.nonNull(countDO)) missingFields.put(RedisKeyConstants.FIELD_FANS_TOTAL, val);
            }
            if (Objects.isNull(rspVO.getNoteTotal())) {
                long val = (Objects.nonNull(countDO) && Objects.nonNull(countDO.getNoteTotal())) ? countDO.getNoteTotal() : 0L;
                rspVO.setNoteTotal(val);
                if (Objects.nonNull(countDO)) missingFields.put(RedisKeyConstants.FIELD_NOTE_TOTAL, val);
            }
            if (Objects.isNull(rspVO.getFollowingTotal())) {
                long val = (Objects.nonNull(countDO) && Objects.nonNull(countDO.getFollowingTotal())) ? countDO.getFollowingTotal() : 0L;
                rspVO.setFollowingTotal(val);
                if (Objects.nonNull(countDO)) missingFields.put(RedisKeyConstants.FIELD_FOLLOWING_TOTAL, val);
            }
            if (Objects.isNull(rspVO.getLikeTotal())) {
                long val = (Objects.nonNull(countDO) && Objects.nonNull(countDO.getLikeTotal())) ? countDO.getLikeTotal() : 0L;
                rspVO.setLikeTotal(val);
                if (Objects.nonNull(countDO)) missingFields.put(RedisKeyConstants.FIELD_LIKE_TOTAL, val);
            }

            if (CollUtil.isNotEmpty(missingFields)) {
                redisBackfillMap.put(RedisKeyConstants.buildCountUserKey(uid), missingFields);
            }
        }

        if (CollUtil.isNotEmpty(redisBackfillMap)) {
            threadPoolTaskExecutor.submit(() -> {
                redisTemplate.executePipelined(new SessionCallback<>() {
                    @Override
                    public Object execute(RedisOperations operations) {
                        redisBackfillMap.forEach((key, fields) -> {
                            operations.opsForHash().putAll(key, fields);
                            long expireTime = 60 * 60 + RandomUtil.randomInt(60 * 60);
                            operations.expire(key, expireTime, TimeUnit.SECONDS);
                        });
                        return null;
                    }
                });
            });
        }

        return Response.success(rspVOS);
    }

    private static Long parseLongOrNull(List<?> list, int index) {
        if (list == null || index >= list.size()) {
            return null;
        }
        Object val = list.get(index);
        return Objects.isNull(val) ? null : Long.parseLong(String.valueOf(val));
    }

    /**
     * blockHandler 函数，原方法调用被限流/降级/系统保护的时候调用
     * 注意, 需要包含限流方法的所有参数，和 BlockException 参数
     * @param findUserCountsByIdReqDTO
     * @param blockException
     */
    public Response<FindUserCountsByIdRspVO> serviceBlockHandler(FindUserCountsByIdReqDTO findUserCountsByIdReqDTO, BlockException blockException) {
        log.warn("## /count/user/count 接口被限流: {}", JsonUtils.toJsonString(findUserCountsByIdReqDTO));

        return Response.success(FindUserCountsByIdRspVO.builder()
                .userId(findUserCountsByIdReqDTO.getUserId())
                .collectTotal(0L)
                .fansTotal(0L)
                .followingTotal(0L)
                .likeTotal(0L)
                .noteTotal(0L)
                .build());
    }


    /**
     * 异步将该用户的 Hash 计数同步到 Redis 中
     *
     * @param userCountHashKey
     * @param userCountDO
     * @param collectTotal
     * @param fansTotal
     * @param noteTotal
     * @param followingTotal
     * @param likeTotal
     */
    private void syncHashCount2Redis(String userCountHashKey, UserCountDO userCountDO, Object collectTotal, Object fansTotal, Object noteTotal, Object followingTotal, Object likeTotal) {

        if (Objects.nonNull(userCountDO)) {
            threadPoolTaskExecutor.submit(() -> {
                // 存放计数
                Map<String, Long> userCountMap = Maps.newHashMap();
                if (Objects.isNull(collectTotal))
                    userCountMap.put(RedisKeyConstants.FIELD_COLLECT_TOTAL, Objects.isNull(userCountDO.getCollectTotal()) ? 0 : userCountDO.getCollectTotal());

                if (Objects.isNull(fansTotal))
                    userCountMap.put(RedisKeyConstants.FIELD_FANS_TOTAL, Objects.isNull(userCountDO.getFansTotal()) ? 0 : userCountDO.getFansTotal());

                if (Objects.isNull(noteTotal))
                    userCountMap.put(RedisKeyConstants.FIELD_NOTE_TOTAL, Objects.isNull(userCountDO.getNoteTotal()) ? 0 : userCountDO.getNoteTotal());

                if (Objects.isNull(followingTotal))
                    userCountMap.put(RedisKeyConstants.FIELD_FOLLOWING_TOTAL, Objects.isNull(userCountDO.getFollowingTotal()) ? 0 : userCountDO.getFollowingTotal());

                if (Objects.isNull(likeTotal))
                    userCountMap.put(RedisKeyConstants.FIELD_LIKE_TOTAL, Objects.isNull(userCountDO.getLikeTotal()) ? 0 : userCountDO.getLikeTotal());

                redisTemplate.executePipelined(new SessionCallback<>() {
                    @Override
                    public Object execute(RedisOperations operations) {
                        // 批量添加 Hash 的计数 Field
                        operations.opsForHash().putAll(userCountHashKey, userCountMap);

                        // 设置随机过期时间 (2小时以内)
                        long expireTime = 60*60 + RandomUtil.randomInt(60 * 60);
                        operations.expire(userCountHashKey, expireTime, TimeUnit.SECONDS);

                        return null;
                    }
                });
            });
        }
    }
}
