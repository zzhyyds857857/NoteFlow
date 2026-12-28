package com.zzh.noteflow.user.relation.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.DateUtils;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import com.zzh.noteflow.user.relation.biz.constant.MQConstants;
import com.zzh.noteflow.user.relation.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.user.relation.biz.domain.dataobject.FansDO;
import com.zzh.noteflow.user.relation.biz.domain.dataobject.FollowingDO;
import com.zzh.noteflow.user.relation.biz.domain.mapper.FansDOMapper;
import com.zzh.noteflow.user.relation.biz.domain.mapper.FollowingDOMapper;
import com.zzh.noteflow.user.relation.biz.enums.LuaResultEnum;
import com.zzh.noteflow.user.relation.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.user.relation.biz.model.dto.*;
import com.zzh.noteflow.user.relation.biz.model.vo.FindFansUserRspVO;
import com.zzh.noteflow.user.relation.biz.model.vo.FindFollowingUserRspVO;
import com.zzh.noteflow.user.relation.biz.rpc.CountRpcService;
import com.zzh.noteflow.user.relation.biz.rpc.UserRpcService;
import com.zzh.noteflow.user.relation.biz.service.RelationService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
public class RelationServiceImpl implements RelationService {
    @Resource
    private UserRpcService userRpcService;
    @Resource
    private CountRpcService countRpcService;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private FollowingDOMapper followingDOMapper;
    @Resource
    private RocketMQTemplate rocketMQTemplate;
    @Resource
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;
    @Resource
    private FansDOMapper fansDOMapper;

    @Override
    public Response<Void> follow(FollowUserReqDTO followUserReqDTO) {
        // 关注的用户 ID
        Long followUserId = followUserReqDTO.getFollowUserId();

        // 当前登录的用户 ID
        Long userId = LoginUserContextHolder.getUserId();

        // 校验：无法关注自己
        if (Objects.equals(userId, followUserId)) {
            throw new BizException(ResponseCodeEnum.CANT_FOLLOW_YOUR_SELF);
        }

        // 校验关注的用户是否存在
        FindUserByIdRspVO findUserByIdRspVO = userRpcService.findById(followUserId);
        if (Objects.isNull(findUserByIdRspVO)) {
            throw new BizException(ResponseCodeEnum.FOLLOW_USER_NOT_EXISTED);
        }

        // 构建当前用户关注列表的 Redis Key
        String followingRedisKey = RedisKeyConstants.buildUserFollowingKey(userId);

        //将 Lua 脚本包装成 Java 对象
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        //ClassPathResource() 从 classpath（资源目录）加载 Lua 脚本文件
        //ResourceScriptSource() 将 ClassPathResource 包装成脚本源对象
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/follow_check_and_add.lua")));

        // 指定 Lua 脚本返回值的数据类型
        script.setResultType(Long.class);

        // 当前时间
        LocalDateTime now = LocalDateTime.now();
        // 当前时间转时间戳
        Long timestamp = DateUtils.localDateTime2Timestamp(now);

        // 执行 Lua 脚本，拿到返回结果
        Long result = redisTemplate.execute(script, Collections.singletonList(followingRedisKey), followUserId, timestamp);

        // 校验 Lua 脚本执行结果
        checkLuaScriptResult(result);


        // 如果ZSet 关注列表不存在
        if (Objects.equals(result, LuaResultEnum.ZSET_NOT_EXIST.getCode())) {
            // 从数据库查询当前用户的关注关系记录（按 user_id 精确查询，而非主键 id）
            List<FollowingDO> followingDOS = followingDOMapper.selectList(
                    new LambdaQueryWrapper<FollowingDO>().eq(FollowingDO::getUserId, userId));
            // 随机过期时间
            // 保底1天+随机秒数
            long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);

            // 若记录为空，直接 ZADD 对象, 并设置过期时间
            if (CollUtil.isEmpty(followingDOS)) {
                DefaultRedisScript<Long> script2 = new DefaultRedisScript<>();
                script2.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/follow_add_and_expire.lua")));
                script2.setResultType(Long.class);
                redisTemplate.execute(script2, Collections.singletonList(followingRedisKey), followUserId,timestamp, expireSeconds);
            }
            else {
                // 若记录不为空，则先将关注关系数据全量同步到 Redis 中，并设置过期时间；
                // 构建 Lua 参数
                Object[] luaArgs = buildLuaArgs(followingDOS, expireSeconds);

                // 执行 Lua 脚本，批量同步关注关系数据到 Redis 中
                DefaultRedisScript<Long> script3 = new DefaultRedisScript<>();
                script3.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/follow_batch_add_and_expire.lua")));
                script3.setResultType(Long.class);
                redisTemplate.execute(script3, Collections.singletonList(followingRedisKey), luaArgs);

                // 将最新的关注关系添加进去 , 再次调用上面的 Lua 脚本：follow_check_and_add.lua
                result =redisTemplate.execute(script, Collections.singletonList(followingRedisKey), followUserId, timestamp);
                // 校验 Lua 脚本执行结果
                checkLuaScriptResult(result);
            }
    }


        // 发送 MQ
        // 构建消息体 DTO
        FollowUserMqDTO followUserMqDTO = FollowUserMqDTO.builder()
                .userId(userId)
                .followUserId(followUserId)
                .createTime(now)
                .build();

        // 构建消息对象，并将 DTO 转成 Json 字符串设置到消息体中（透传 X-Trace-Id）
        Message<String> message = buildTracedMqMessage(followUserMqDTO);

        // 通过冒号连接, 可让 MQ 发送给主题 Topic 时，携带上标签 Tag
        String destination = MQConstants.TOPIC_FOLLOW_OR_UNFOLLOW + ":" + MQConstants.TAG_FOLLOW;

        log.info("==> 开始发送关注操作 MQ, 消息体: {}", followUserMqDTO);

        String hashKey = String.valueOf(userId);

        // 按 userId 顺序发送 MQ 消息，与消费端 ORDERLY 模式保持一致，防止同一用户关注/取关乱序
        rocketMQTemplate.asyncSendOrderly(destination, message, hashKey, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> MQ 发送异常: ", throwable);
            }
        });

        return Response.success();
    }

    /**
     * 取关用户
     *
     * @param unfollowUserReqDTO
     * @return
     */
    @Override
    public Response<Void> unfollow(UnfollowUserReqDTO unfollowUserReqDTO) {
        // 想要取关了用户 ID
        Long unfollowUserId = unfollowUserReqDTO.getUnfollowUserId();
        // 当前登录用户 ID
        Long userId = LoginUserContextHolder.getUserId();

        // 无法取关自己
        if (Objects.equals(userId, unfollowUserId)) {
            throw new BizException(ResponseCodeEnum.CANT_UNFOLLOW_YOUR_SELF);
        }

        // 校验取关的用户是否存在
        FindUserByIdRspVO findUserByIdRspVO = userRpcService.findById(unfollowUserId);

        if (Objects.isNull(findUserByIdRspVO)) {
            throw new BizException(ResponseCodeEnum.FOLLOW_USER_NOT_EXISTED);
        }


        // 当前用户的关注列表 Redis Key
        String followingRedisKey = RedisKeyConstants.buildUserFollowingKey(userId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/unfollow_check_and_delete.lua")));
        // 返回值类型
        script.setResultType(Long.class);

        // 执行 Lua 脚本，拿到返回结果
        Long result = redisTemplate.execute(script, Collections.singletonList(followingRedisKey), unfollowUserId);

        // 校验 Lua 脚本执行结果
        // 取关的用户不在关注列表中
        if (Objects.equals(result, LuaResultEnum.NOT_FOLLOWED.getCode())) {
            throw new BizException(ResponseCodeEnum.NOT_FOLLOWED);
        }

        if (Objects.equals(result, LuaResultEnum.ZSET_NOT_EXIST.getCode())) { // ZSET 关注列表不存在
            // 从数据库查询当前用户的关注关系记录（按 user_id 精确查询，而非主键 id）
            List<FollowingDO> followingDOS = followingDOMapper.selectList(
                    new LambdaQueryWrapper<FollowingDO>().eq(FollowingDO::getUserId, userId));

            // 随机过期时间
            // 保底1天+随机秒数
            long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);

            // 若记录为空，则表示还未关注任何人，提示还未关注对方
            if (CollUtil.isEmpty(followingDOS)) {
                throw new BizException(ResponseCodeEnum.NOT_FOLLOWED);
            } else { // 若记录不为空，则将关注关系数据全量同步到 Redis 中，并设置过期时间；
                // 构建 Lua 参数
                Object[] luaArgs = buildLuaArgs(followingDOS, expireSeconds);

                // 执行 Lua 脚本，批量同步关注关系数据到 Redis 中
                DefaultRedisScript<Long> script3 = new DefaultRedisScript<>();
                script3.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/follow_batch_add_and_expire.lua")));
                script3.setResultType(Long.class);
                redisTemplate.execute(script3, Collections.singletonList(followingRedisKey), luaArgs);

                // 再次调用上面的 Lua 脚本：unfollow_check_and_delete.lua , 将取关的用户删除
                result = redisTemplate.execute(script, Collections.singletonList(followingRedisKey), unfollowUserId);
                // 再次校验结果
                if (Objects.equals(result, LuaResultEnum.NOT_FOLLOWED.getCode())) {
                    throw new BizException(ResponseCodeEnum.NOT_FOLLOWED);
                }
            }
        }


        // 发送 MQ
        // 构建消息体 DTO
        UnfollowUserMqDTO unfollowUserMqDTO = UnfollowUserMqDTO.builder()
                .userId(userId)
                .unfollowUserId(unfollowUserId)
                .createTime(LocalDateTime.now())
                .build();

        // 构建消息对象，并将 DTO 转成 Json 字符串设置到消息体中（透传 X-Trace-Id）
        Message<String> message = buildTracedMqMessage(unfollowUserMqDTO);

        // 通过冒号连接, 可让 MQ 发送给主题 Topic 时，携带上标签 Tag
        String destination = MQConstants.TOPIC_FOLLOW_OR_UNFOLLOW + ":" + MQConstants.TAG_UNFOLLOW;

        log.info("==> 开始发送取关操作 MQ, 消息体: {}", unfollowUserMqDTO);

        String hashKey = String.valueOf(userId);

        // 按 userId 顺序发送 MQ 消息，与消费端 ORDERLY 模式保持一致，防止同一用户关注/取关乱序
        rocketMQTemplate.asyncSendOrderly(destination, message, hashKey, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> MQ 发送异常: ", throwable);
            }
        });

        return Response.success();
    }

    @Override
    public PageResponse<FindFollowingUserRspVO> findFollowingList(FindFollowingListReqDTO findFollowingListReqDTO) {
        // 想要查询的用户 ID
        Long userId = findFollowingListReqDTO.getUserId();
        // 请求页码
        Integer pageNo = findFollowingListReqDTO.getPageNo();

        // 先从 Redis 中查询
        String followingListRedisKey = RedisKeyConstants.buildUserFollowingKey(userId);

        // 查询目标用户关注列表 ZSet 的总数据量
        Long total = redisTemplate.opsForZSet().zCard(followingListRedisKey);

        // 每页展示 10 条数据
        Long pageSize=10L;
        
        // 返参
        List<FindFollowingUserRspVO> findFollowingUserRspVOS=null;

        if(total>0){// 缓存中有数据
            // 计算一共多少页
            long totalPage = PageResponse.getTotalPage(total, pageSize);

            // 请求的页码超出了总页数
            if(pageNo>totalPage){
                return PageResponse.success(null, pageNo, total);
            }

            // 准备从 Redis 中查询 ZSet 分页数据
            // 每页 10 个元素，计算偏移量
            long offset = (pageNo - 1) * pageSize;

            // 使用 ZREVRANGEBYSCORE 命令按 score 降序获取元素，同时使用 LIMIT 子句实现分页
            // 注意：这里使用了 Double.POSITIVE_INFINITY（无上限） 和 Double.NEGATIVE_INFINITY（无下限） 作为分数范围
            // 因为关注列表最多有 1000 个元素，这样可以确保获取到所有的元素
            Set<Object> followingUserIdsSet = redisTemplate.opsForZSet()
                    .reverseRangeByScore(followingListRedisKey, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, offset, pageSize);


            if(CollUtil.isNotEmpty(followingUserIdsSet)){
                // 提取所有用户 ID 到集合中 简单类型序列化是直接转为字符串所以反序列化结果就是原始值
                List<Long> userIds = followingUserIdsSet.stream().map(object -> Long.valueOf(object.toString())).toList();

                // RPC: 批量查询用户信息，并将 DTO 转换为 VO 返回
                findFollowingUserRspVOS = rpcUserServiceAndDTO2VO(userIds, findFollowingUserRspVOS);
            }
        }
        else {
            // 若 Redis 中没有数据，则从数据库查询
            // 先查询关注列表的总数据量
            LambdaQueryWrapper<FollowingDO> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(FollowingDO::getUserId, userId);
            Long count = followingDOMapper.selectCount(queryWrapper);

            // 赋值真实的总数据量
            total = count;

            // 计算一共多少页
            long totalPage = PageResponse.getTotalPage(count, pageSize);

            // 请求的页码超出了总页数
            if (pageNo > totalPage) return PageResponse.success(null, pageNo, count);

            // 分页查询关注列表
            Page<FollowingDO> page= new Page<>(pageNo, pageSize);// 分页对象 当前页码、每页条数
            LambdaQueryWrapper<FollowingDO> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(FollowingDO::getUserId, userId)
                    .orderByDesc(FollowingDO::getCreateTime);
            Page<FollowingDO> result = followingDOMapper.selectPage(page, wrapper);
            List<FollowingDO> followingDOS = result.getRecords();


            if(CollUtil.isNotEmpty(followingDOS)){
                // 提取所有关注用户 ID 到集合中
                List<Long> userIds = followingDOS.stream().map(FollowingDO::getFollowingUserId).toList();

                // RPC: 调用用户服务，并将 userId 转换为 VO返回
                findFollowingUserRspVOS = rpcUserServiceAndDTO2VO(userIds, findFollowingUserRspVOS);

                // 异步将关注列表全量同步到 Redis
                threadPoolTaskExecutor.submit(() -> syncFollowingList2Redis(userId));

            }



        }
        return PageResponse.success(findFollowingUserRspVOS, pageNo, total);
    }

    @Override
    public PageResponse<FindFansUserRspVO> findFansList(FindFansListReqDTO findFansListReqDTO) {
        // 想要查询的用户 ID
        Long userId = findFansListReqDTO.getUserId();
        // 请求页码
        Integer pageNo = findFansListReqDTO.getPageNo();

        // 先从 Redis 中查询
        String fansListRedisKey = RedisKeyConstants.buildUserFansKey(userId);

        // 查询目标用户粉丝列表 ZSet 的总数据量
        Long total = redisTemplate.opsForZSet().zCard(fansListRedisKey);

        // 返参
        List<FindFansUserRspVO> findFansUserRspVOS = null;

        // 每页展示 10 条数据
        Long pageSize=10L;

        if(total>0){// 缓存中有数据
            // 计算一共多少页
            long totalPage = PageResponse.getTotalPage(total, pageSize);

            // 请求的页码超出了总页数
            if(pageNo>totalPage) {
                return PageResponse.success(null, pageNo, total);
            }

            // 准备从 Redis 中查询 ZSet 分页数据
            // 每页 10 个元素，计算偏移量
            long offset = (pageNo - 1) * pageSize;

            // 使用 ZREVRANGEBYSCORE 命令按 score 降序获取元素，同时使用 LIMIT 子句实现分页 score member
            Set<Object> followingUserIdsSet = redisTemplate.opsForZSet()//只返回 member
                    .reverseRangeByScore(fansListRedisKey, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, offset, pageSize);

            if(CollUtil.isNotEmpty(followingUserIdsSet)){
                // 提取所有用户 ID 到集合中 简单类型序列化是直接转为字符串所以反序列化结果就是原始值
                List<Long> userIds = followingUserIdsSet.stream().map(object -> Long.valueOf(object.toString())).toList();

                // RPC: 批量查询用户信息
                findFansUserRspVOS = rpcUserServiceAndCountServiceAndDTO2VO(userIds, findFansUserRspVOS);
            }
        }else {
            // 若 Redis 缓存中无数据，则查询数据库
            // // 先查询粉丝列表的总数据量
            LambdaQueryWrapper<FansDO> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(FansDO::getUserId, userId);
            Long count = fansDOMapper.selectCount(queryWrapper);

            total = count;

            // 计算一共多少页
            long totalPage = PageResponse.getTotalPage(count, pageSize);

            // 请求的页码超出了总页数（只允许查询前 500 页）
            if(pageNo>totalPage||pageNo>500) return PageResponse.success(null, pageNo, count);

            // 分页查询关注列表
            Page<FansDO> page= new Page<>(pageNo, pageSize);
            LambdaQueryWrapper<FansDO> wrapper = new LambdaQueryWrapper<>();
            wrapper.select(FansDO::getFansUserId)
                    .eq(FansDO::getUserId, userId)
                    .orderByDesc(FansDO::getCreateTime);
            Page<FansDO> result = fansDOMapper.selectPage(page, wrapper);
            List<FansDO> fansDOS = result.getRecords();

            // 若记录不为空
            if(CollUtil.isNotEmpty(fansDOS)){
                // 提取所有粉丝用户 ID 到集合中
                List<Long> userIds = fansDOS.stream()
                        .map(fansDO -> fansDO.getFansUserId())
                        .toList();

                // RPC: 调用用户服务，并将 userId 转换为 VO返回
                findFansUserRspVOS = rpcUserServiceAndCountServiceAndDTO2VO(userIds, findFansUserRspVOS);

                // 异步将粉丝列表同步到 Redis（最多5000条）
                threadPoolTaskExecutor.submit(() -> syncFansList2Redis(userId));
            }
        }
        return PageResponse.success(findFansUserRspVOS, pageNo, total);
    }

    /**
     * 粉丝列表同步到 Redis（最多5000条）
     * @param userId
     */
    private void syncFansList2Redis(Long userId) {
        // 查询粉丝列表（最多5000位用户）
        LambdaQueryWrapper<FansDO> queryWrapper = new LambdaQueryWrapper<>();
        Page<FansDO> page= new Page<>(1, 5000);
        queryWrapper.select(FansDO::getFansUserId, FansDO::getCreateTime)
                .eq(FansDO::getUserId, userId)
                .orderByDesc(FansDO::getCreateTime);
        Page<FansDO> result = fansDOMapper.selectPage(page, queryWrapper);
        List<FansDO> fansDOS = result.getRecords();

        if(CollUtil.isNotEmpty(fansDOS)){
            // 用户粉丝列表 Redis Key
            String fansListRedisKey = RedisKeyConstants.buildUserFansKey(userId);

            // 随机过期时间
            // 保底1天+随机秒数
            long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);

            // 构建 Lua 参数
            Object[] luaArgs = buildFansZSetLuaArgs(fansDOS, expireSeconds);

            // 执行 Lua 脚本，批量同步关注关系数据到 Redis 中
            DefaultRedisScript<Long>script = new DefaultRedisScript<>();
            script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/follow_batch_add_and_expire.lua")));
            script.setResultType(Long.class);

            redisTemplate.execute(script,Collections.singletonList(fansListRedisKey),luaArgs);
        }
    }

    private static Object[] buildFansZSetLuaArgs(List<FansDO> fansDOS, long expireSeconds) {
        int argsLength = fansDOS.size() * 2 + 1; // 每个粉丝关系有 2 个参数（score 和 value），再加一个过期时间
        Object[] luaArgs = new Object[argsLength];

        int i = 0;
        for (FansDO fansDO : fansDOS) {
            luaArgs[i] = DateUtils.localDateTime2Timestamp(fansDO.getCreateTime()); // 粉丝的关注时间作为 score
            luaArgs[i + 1] = fansDO.getFansUserId();          // 粉丝的用户 ID 作为 ZSet value
            i += 2;
        }

        luaArgs[argsLength - 1] = expireSeconds; // 最后一个参数是 ZSet 的过期时间
        return luaArgs;
    }

    /**
     * RPC: RPC: 调用用户服务，并将 userIds 转换为 VO返回
     * @param userIds
     * @param findFansUserRspVOS
     * @return
     */
    private List<FindFansUserRspVO> rpcUserServiceAndCountServiceAndDTO2VO(List<Long> userIds, List<FindFansUserRspVO> findFansUserRspVOS) {
        List<FindUserByIdRspVO> findUserByIdRspVOS = userRpcService.findByIds(userIds);

        if (CollUtil.isNotEmpty(findUserByIdRspVOS)) {
            // 批量查询粉丝的计数数据（笔记数、粉丝数），下游异常时降级为默认值 0L
            Map<Long, FindUserCountsByIdRspVO> countMap = Collections.emptyMap();
            try {
                List<FindUserCountsByIdRspVO> userCounts = countRpcService.findUsersCountByIds(userIds);
                if (CollUtil.isNotEmpty(userCounts)) {
                    countMap = userCounts.stream()
                            .filter(vo -> Objects.nonNull(vo.getUserId()))
                            .collect(Collectors.toMap(
                                    FindUserCountsByIdRspVO::getUserId,
                                    vo -> vo,
                                    (a, b) -> a));
                }
            } catch (Exception e) {
                log.warn("## 批量查询粉丝计数异常，降级为默认 0: userIds={}", userIds, e);
            }

            Map<Long, FindUserCountsByIdRspVO> finalCountMap = countMap;
            findFansUserRspVOS = findUserByIdRspVOS.stream()
                    .map(findUserByIdRspVO -> {
                        FindUserCountsByIdRspVO counts = finalCountMap.get(findUserByIdRspVO.getId());
                        long noteTotal = (Objects.nonNull(counts) && Objects.nonNull(counts.getNoteTotal())) ? counts.getNoteTotal() : 0L;
                        long fansTotal = (Objects.nonNull(counts) && Objects.nonNull(counts.getFansTotal())) ? counts.getFansTotal() : 0L;
                        return FindFansUserRspVO.builder()
                                .userId(findUserByIdRspVO.getId())
                                .avatar(findUserByIdRspVO.getAvatar())
                                .nickname(findUserByIdRspVO.getNickName())
                                .noteTotal(noteTotal)
                                .fansTotal(fansTotal)
                                .build();
                    })
                    .toList();
        }
        return findFansUserRspVOS;
    }

    /**
     * 异步将关注列表全量同步到 Redis
     * @param userId
     */
    private void syncFollowingList2Redis(Long userId) {
        // 查询全量关注用户列表（1000位用户）
        LambdaQueryWrapper<FollowingDO> queryWrapper = new LambdaQueryWrapper<>();
        Page<FollowingDO> page = new Page<>(1, 1000);
        queryWrapper.select(FollowingDO::getFollowingUserId, FollowingDO::getCreateTime)
                .eq(FollowingDO::getUserId, userId)
                .orderByDesc(FollowingDO::getCreateTime);
        Page<FollowingDO> result = followingDOMapper.selectPage(page, queryWrapper);
        List<FollowingDO> followingDOS = result.getRecords();
        
        if(CollUtil.isNotEmpty(followingDOS)){
            // 用户关注列表 Redis Key
            String followingListRedisKey = RedisKeyConstants.buildUserFollowingKey(userId);

            // 随机过期时间
            // 保底1天+随机秒数
            long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);

            // 构建 Lua 参数
            Object[] luaArgs = buildLuaArgs(followingDOS, expireSeconds);

            // 执行 Lua 脚本，批量同步关注关系数据到 Redis 中
            DefaultRedisScript<Long> script = new DefaultRedisScript<>();
            script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/follow_batch_add_and_expire.lua")));
            script.setResultType(Long.class);
            redisTemplate.execute(script,Collections.singletonList(followingListRedisKey),luaArgs);
        }
    }

    /**
     * RPC: 调用用户服务，并将 userIds 转换为 VO返回
     *
     * @param userIds 用户 ID 列表
     * @param findFollowingUserRspVOS 返回的 VO 列表
     * @return VO 列表
     */
    private List<FindFollowingUserRspVO> rpcUserServiceAndDTO2VO(List<Long> userIds, List<FindFollowingUserRspVO> findFollowingUserRspVOS) {
        List<FindUserByIdRspVO> findUserByIdRspVOS = userRpcService.findByIds(userIds);

        if(CollUtil.isNotEmpty(findUserByIdRspVOS)){
            findFollowingUserRspVOS = findUserByIdRspVOS.stream().map(findUserByIdRspVO -> FindFollowingUserRspVO
                    .builder().userId(findUserByIdRspVO.getId()).avatar(findUserByIdRspVO.getAvatar())
                    .nickname(findUserByIdRspVO.getNickName())
                    .introduction(findUserByIdRspVO.getIntroduction()).build()).toList();
        }
        return findFollowingUserRspVOS;
    }

    /**
     * 校验 Lua 脚本结果，根据状态码抛出对应的业务异常
     *
     * @param result Lua 脚本返回结果
     */
    private static void checkLuaScriptResult(Long result){
        LuaResultEnum luaResultEnum = LuaResultEnum.valueOf(result);

        if (Objects.isNull(luaResultEnum)) throw new RuntimeException("Lua 返回结果错误");
        // 判断返回结果
        switch (luaResultEnum){
            // 关注数已达到上限
            case FOLLOW_LIMIT -> throw new BizException(ResponseCodeEnum.FOLLOWING_COUNT_LIMIT);
            // 已经关注了该用户
            case ALREADY_FOLLOWED -> throw new BizException(ResponseCodeEnum.ALREADY_FOLLOWED);
        }
    }

    /**
     * 构建 Lua 脚本参数
     *
     * @param followingDOS
     * @param expireSeconds
     * @return
     */
    private static Object[] buildLuaArgs(List<FollowingDO> followingDOS, long expireSeconds) {
        int argsLength = followingDOS.size() * 2 + 1; // 每个关注关系有 2 个参数（score 和 value），再加一个过期时间
        Object[] luaArgs = new Object[argsLength];

        int i = 0;
        for (FollowingDO following : followingDOS) {
            luaArgs[i] = DateUtils.localDateTime2Timestamp(following.getCreateTime()); // 关注时间作为 score
            luaArgs[i + 1] = following.getFollowingUserId();          // 关注的用户 ID 作为 ZSet value
            i += 2;
        }
        luaArgs[argsLength - 1] = expireSeconds; // 最后一个参数是 ZSet 的过期时间
        return luaArgs;
    }

    /** 构建携带当前链路 X-Trace-Id 的 MQ 消息 */
    private Message<String> buildTracedMqMessage(Object payload) {
        MessageBuilder<String> builder = MessageBuilder.withPayload(JsonUtils.toJsonString(payload));
        String traceId = TraceIdContextHolder.getTraceId();
        if (StringUtils.isNotBlank(traceId)) {
            builder.setHeader(GlobalConstants.TRACE_ID_HEADER, traceId);
        }
        return builder.build();
    }
}
