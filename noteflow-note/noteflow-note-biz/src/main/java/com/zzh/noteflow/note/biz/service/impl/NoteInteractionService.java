package com.zzh.noteflow.note.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.google.common.collect.Lists;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.DateUtils;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.note.biz.constant.MQConstants;
import com.zzh.noteflow.note.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteCollectionDO;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteLikeDO;
import com.zzh.noteflow.note.biz.domain.mapper.NoteCollectionDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.NoteLikeDOMapper;
import com.zzh.noteflow.note.biz.enums.CollectUnCollectNoteTypeEnum;
import com.zzh.noteflow.note.biz.enums.LikeUnlikeNoteTypeEnum;
import com.zzh.noteflow.note.biz.enums.NoteCollectLuaResultEnum;
import com.zzh.noteflow.note.biz.enums.NoteLikeLuaResultEnum;
import com.zzh.noteflow.note.biz.enums.NoteUnCollectLuaResultEnum;
import com.zzh.noteflow.note.biz.enums.NoteUnlikeLuaResultEnum;
import com.zzh.noteflow.note.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.note.biz.model.dto.CollectNoteReqDTO;
import com.zzh.noteflow.note.biz.model.dto.LikeNoteReqDTO;
import com.zzh.noteflow.note.biz.model.dto.UnCollectNoteReqDTO;
import com.zzh.noteflow.note.biz.model.dto.UnlikeNoteReqDTO;
import com.zzh.noteflow.note.biz.model.dto.mq.CollectUnCollectNoteMqDTO;
import com.zzh.noteflow.note.biz.model.dto.mq.LikeUnlikeNoteMqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.Objects;

import static com.zzh.noteflow.note.biz.enums.NoteCollectLuaResultEnum.NOTE_COLLECTED;
import static com.zzh.noteflow.note.biz.enums.NoteCollectLuaResultEnum.NOT_EXIST;
import static com.zzh.noteflow.note.biz.enums.NoteUnCollectLuaResultEnum.NOTE_NOT_COLLECTED;

/**
 * 笔记互动领域服务：负责点赞、取消点赞、收藏、取消收藏写链路
 */
@Service
@Slf4j
public class NoteInteractionService {

    @Resource
    private RedisTemplate<String, String> redisTemplate;
    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;
    @Resource
    private RocketMQTemplate rocketMQTemplate;
    @Resource
    private NoteLikeDOMapper noteLikeDOMapper;
    @Resource
    private NoteCollectionDOMapper noteCollectionDOMapper;
    @Resource
    private NoteQueryService noteQueryService;
    @Resource
    private NoteLikeFilterHelper noteLikeFilterHelper;

    /**
     * 点赞落库模式（压测对比用，配置项：noteflow.note.like-mode）
     * async - Bloom/ZSet + RocketMQ 异步批量落库（项目原方案，默认）
     * sync  - 同步直接 upsert MySQL（对照基准：对比同步写库与 MQ 削峰的 RT/TPS 差异）
     */
    @Value("${noteflow.note.like-mode:async}")
    private String likeMode = "async";

    public Response<Void> likeNote(LikeNoteReqDTO likeNoteReqDTO) {
        // 笔记ID
        Long noteId = likeNoteReqDTO.getId();

        // 1. 校验笔记是否真实存在，若存在，则获取发布者用户 ID
        Long creatorId = noteQueryService.checkNoteIsExistAndGetCreatorId(noteId);

        // 2. 布隆过滤器快速判断是否已点赞
        // 当前登录用户ID
        Long userId = LoginUserContextHolder.getUserId();
        // 点赞状态过滤器 Key（Bloom / Roaring Bitmap 由配置 like-check 决定）
        String userNoteLikeFilterKey = noteLikeFilterHelper.buildUserNoteLikeFilterKey(userId);

        DefaultRedisScript<Long>script=new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource(noteLikeFilterHelper.likeCheckLuaPath())));
        // 返回值类型
        script.setResultType(Long.class);

        // 执行 Lua 脚本，拿到返回结果
        Long result = redisTemplate.execute(script, Collections.singletonList(userNoteLikeFilterKey), noteId);
        NoteLikeLuaResultEnum noteLikeLuaResultEnum = NoteLikeLuaResultEnum.valueOf(result);

        // 用户点赞列表 ZSet Key
        String userNoteLikeZSetKey = RedisKeyConstants.buildUserNoteLikeZSetKey(userId);

        //根据布隆过滤器结果分支处理
        switch (noteLikeLuaResultEnum){
            // Redis 中布隆过滤器不存在（因为正常点赞首先添加到布隆过滤器）
            case NOT_EXIST -> {//说明肯定没点赞过
                LambdaQueryWrapper<NoteLikeDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.eq(NoteLikeDO::getUserId, userId)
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
                            noteLikeFilterHelper.batchAddNoteLike2FilterAndExpire(userId, expireSeconds, userNoteLikeFilterKey));
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_LIKED);
                }

                // 若目标笔记未被点赞，查询当前用户是否有点赞其他笔记，有则同步初始化布隆过滤器
                noteLikeFilterHelper.batchAddNoteLike2FilterAndExpire(userId, expireSeconds, userNoteLikeFilterKey);

                // 若数据库中也没有目标笔记点赞记录，说明该用户还未点赞过目标笔记
                // 直接加入布隆过滤器 依赖上一步的结果 必须等初始化完成
                script.setScriptSource(new ResourceScriptSource(new ClassPathResource(noteLikeFilterHelper.likeAddLuaPath())));
                script.setResultType(Long.class);
                redisTemplate.execute(script, Collections.singletonList(userNoteLikeFilterKey), noteId, expireSeconds);

            }
            // 目标笔记已经被点赞 (可能存在误判，需要进一步确认)布隆过滤器不支持删除取消点赞但还在
            case NOTE_LIKED -> {//说明可能点赞过
                // 校验 ZSet 列表中是否包含被点赞的笔记ID

                // 获取指定 noteId 在 ZSet 中的分数
                Double score = redisTemplate.opsForZSet().score(userNoteLikeZSetKey, noteId);
                // 如果 score 不为 null，说明确实已点赞，抛出异常
                if(Objects.nonNull(score)){
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_LIKED);
                }

                // 若 Score 为空，则表示 ZSet 点赞列表中不存在 可能是布隆过滤器误判，实际未点赞
                //查询数据库校验
                LambdaQueryWrapper<NoteLikeDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.eq(NoteLikeDO::getUserId, userId)
                        .eq(NoteLikeDO::getNoteId, noteId)
                        .eq(NoteLikeDO::getStatus, 1)
                        .last("limit 1");
                Long count = noteLikeDOMapper.selectCount(queryWrapper);

                if(count > 0) {
                    // 数据库里面有点赞记录，而 Redis 中 ZSet 不存在，需要重新异步初始化 ZSet
                    noteLikeFilterHelper.asynInitUserNoteLikesZSet(userId, userNoteLikeZSetKey);
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_LIKED);}
            }
        }

        // 3. 更新用户 ZSET 点赞列表
        LocalDateTime now = LocalDateTime.now();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/note_like_check_and_update_zset.lua")));
        // 返回值类型
        script.setResultType(Long.class);
        // 执行 Lua 脚本，拿到返回结果
        result = redisTemplate.execute(script, Collections.singletonList(userNoteLikeZSetKey), noteId, DateUtils.localDateTime2Timestamp(now));

        // 若 ZSet 列表不存在，需要重新初始化
        if(Objects.equals(result,NoteLikeLuaResultEnum.NOT_EXIST.getCode())){
            // 查询当前用户最新点赞的 100 篇笔记
            List<NoteLikeDO> noteLikeDOS = noteLikeDOMapper.selectLikedByUserIdAndLimit(userId, 100);

            // 保底1天+随机秒数
            long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);

            DefaultRedisScript<Long> script2=new DefaultRedisScript<>();
            // Lua 脚本路径
            script2.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/batch_add_note_like_zset_and_expire.lua")));
            // 返回值类型
            script2.setResultType(Long.class);

            // 若数据库中存在点赞记录，需要批量同步
            if(CollUtil.isNotEmpty(noteLikeDOS)){
                // 构建 Lua 参数
                Object[] luaArgs = noteLikeFilterHelper.buildNoteLikeZSetLuaArgs(noteLikeDOS, expireSeconds);
                redisTemplate.execute(script2, Collections.singletonList(userNoteLikeZSetKey), luaArgs);
                // 再次调用 note_like_check_and_update_zset.lua 脚本，将点赞的笔记添加到 zset 中
                redisTemplate.execute(script, Collections.singletonList(userNoteLikeZSetKey), noteId, DateUtils.localDateTime2Timestamp(now));
            }
            else {// 若数据库中，无点赞过的笔记记录，则直接将当前点赞的笔记 ID 添加到 ZSet 中，随机过期时间
                List<Object> luaArgs = Lists.newArrayList();
                luaArgs.add(DateUtils.localDateTime2Timestamp(LocalDateTime.now())); // score ：点赞时间戳
                luaArgs.add(noteId); // 当前点赞的笔记 ID
                luaArgs.add(expireSeconds); // 随机过期时间

                redisTemplate.execute(script2, Collections.singletonList(userNoteLikeZSetKey), luaArgs.toArray());
            }
        }
        // 4. 落库：sync 模式在请求内直接写 MySQL；async 模式交给 MQ（默认）
        // ⚠ 注意：like-mode=sync 仅用于压测时做「同步 vs 异步」对照，生产环境不要开启（会让写库回到请求链路上）
        if (useSyncWrite()) {
            NoteLikeDO noteLikeDO = NoteLikeDO.builder()
                    .userId(userId)
                    .noteId(noteId)
                    .createTime(now)
                    .status(1)
                    .build();
            noteLikeDOMapper.batchInsertOrUpdate(Lists.newArrayList(noteLikeDO));
            return Response.success();
        }

        // 发送 MQ, 将点赞数据落库
        LikeUnlikeNoteMqDTO likeUnlikeNoteMqDTO = LikeUnlikeNoteMqDTO.builder()
                .userId(userId)
                .noteId(noteId)
                .type(LikeUnlikeNoteTypeEnum.LIKE.getCode())
                .createTime(now)
                .noteCreatorId(creatorId) // 笔记发布者 ID
                .build();

        Message<String> message = buildTracedMqMessage(likeUnlikeNoteMqDTO);
        String destination = MQConstants.TOPIC_LIKE_OR_UNLIKE + ":" + MQConstants.TAG_LIKE;
        String hashKey = String.valueOf(userId);

        //生产端必须让同一用户的消息落入同一队列 同一队列的消息被单线程按序消费
        rocketMQTemplate.asyncSendOrderly(destination, message, hashKey,new SendCallback() {

            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【笔记点赞】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【笔记点赞】MQ 发送异常: ", throwable);
            }
        });
        return Response.success();
    }

    /**
     * 取消点赞笔记
     * @param unlikeNoteReqDTO
     * @return
     */
    public Response<Void> unlikeNote(UnlikeNoteReqDTO unlikeNoteReqDTO) {
        // 笔记ID
        Long noteId = unlikeNoteReqDTO.getId();

        // 1. 校验笔记是否真实存在，若存在，则获取发布者用户 ID
        Long creatorId = noteQueryService.checkNoteIsExistAndGetCreatorId(noteId);

        // 2. 校验笔记是否被点赞过
        Long userId = LoginUserContextHolder.getUserId();

        // 点赞状态过滤器 Key（Bloom / Roaring Bitmap 由配置 like-check 决定）
        String userNoteLikeFilterKey = noteLikeFilterHelper.buildUserNoteLikeFilterKey(userId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource(noteLikeFilterHelper.unlikeCheckLuaPath())));
        // 返回值类型
        script.setResultType(Long.class);
        Long result = redisTemplate.execute(script, Collections.singletonList(userNoteLikeFilterKey), noteId);

        NoteUnlikeLuaResultEnum noteUnlikeLuaResultEnum = NoteUnlikeLuaResultEnum.valueOf(result);

        switch (noteUnlikeLuaResultEnum){
        // 布隆过滤器不存在
        case NOT_EXIST -> {
            // 异步初始化布隆过滤器
            threadPoolTaskExecutor.submit(() -> {
                // 保底1天+随机秒数
                long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);
                noteLikeFilterHelper.batchAddNoteLike2FilterAndExpire(userId, expireSeconds, userNoteLikeFilterKey);
            });

            // 从数据库中校验目标笔记是否被点赞
            LambdaQueryWrapper<NoteLikeDO> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(NoteLikeDO::getUserId, userId)
                    .eq(NoteLikeDO::getNoteId, noteId)
                    .eq(NoteLikeDO::getStatus, 1);
            Long count = noteLikeDOMapper.selectCount(queryWrapper);
            // 未点赞，无法取消点赞操作，抛出业务异常
            if(count==0)throw new BizException(ResponseCodeEnum.NOTE_NOT_LIKED);
        }
        // 布隆过滤器校验目标笔记未被点赞（判断绝对正确）
        case NOTE_NOT_LIKED -> throw new BizException(ResponseCodeEnum.NOTE_NOT_LIKED);
    }
        // 3. 能走到这里，说明布隆过滤器判断已点赞，直接删除 ZSET 中已点赞的笔记 ID
        // (可能存在很小几率的误判的情况) 为了校验这些小几率事件，当 ZSET 中不存在时，就不得不查数据库来校验，这就导致大部分流量都会打到数据库，导致数据库压力太大 这里的误判是可以容忍
        // 用户点赞列表 ZSet Key
        String userNoteLikeZSetKey = RedisKeyConstants.buildUserNoteLikeZSetKey(userId);
        redisTemplate.opsForZSet().remove(userNoteLikeZSetKey, noteId);

        // 4. 落库：sync 模式在请求内直接写 MySQL；async 模式交给 MQ（默认）
        // ⚠ 注意：like-mode=sync 仅用于压测时做「同步 vs 异步」对照，生产环境不要开启（会让写库回到请求链路上）
        if (useSyncWrite()) {
            NoteLikeDO noteLikeDO = NoteLikeDO.builder()
                    .userId(userId)
                    .noteId(noteId)
                    .createTime(LocalDateTime.now())
                    .status(0)
                    .build();
            noteLikeDOMapper.batchInsertOrUpdate(Lists.newArrayList(noteLikeDO));
            return Response.success();
        }

        // 发送 MQ, 数据更新落库
        // 构建消息体 DTO
        LikeUnlikeNoteMqDTO likeUnlikeNoteMqDTO = LikeUnlikeNoteMqDTO.builder()
                .userId(userId)
                .noteId(noteId)
                .type(LikeUnlikeNoteTypeEnum.UNLIKE.getCode()) // 取消点赞笔记
                .createTime(LocalDateTime.now())
                .noteCreatorId(creatorId) // 笔记发布者 ID
                .build();

        // 构建消息对象，并将 DTO 转成 Json 字符串设置到消息体中
        Message<String> message = buildTracedMqMessage(likeUnlikeNoteMqDTO);

        // 通过冒号连接, 可让 MQ 发送给主题 Topic 时，携带上标签 Tag
        String destination = MQConstants.TOPIC_LIKE_OR_UNLIKE + ":" + MQConstants.TAG_UNLIKE;

        String hashKey = String.valueOf(userId);

        // 异步发送 MQ 消息，提升接口响应速度
        rocketMQTemplate.asyncSendOrderly(destination, message, hashKey, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【笔记取消点赞】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【笔记取消点赞】MQ 发送异常: ", throwable);
            }
        });

        return Response.success();
    }

    public Response<Void> collectNote(CollectNoteReqDTO collectNoteReqDTO) {
        // 笔记ID
        Long noteId = collectNoteReqDTO.getId();

        // 1. 校验笔记是否真实存在，若存在，则获取发布者用户 ID
        Long creatorId = noteQueryService.checkNoteIsExistAndGetCreatorId(noteId);

        // 2. 判断目标笔记，是否已经收藏过
        // 当前登录用户ID
        Long userId = LoginUserContextHolder.getUserId();

        // 布隆过滤器 Key
        String bloomUserNoteCollectListKey = RedisKeyConstants.buildBloomUserNoteCollectListKey(userId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/bloom_note_collect_check.lua")));
        // 返回值类型
        script.setResultType(Long.class);

        // 执行 Lua 脚本，拿到返回结果
        Long result = redisTemplate.execute(script, Collections.singletonList(bloomUserNoteCollectListKey), noteId);

        NoteCollectLuaResultEnum noteCollectLuaResultEnum = NoteCollectLuaResultEnum.valueOf(result);
        // 构建 Redis ZSetKey
        String userNoteCollectZSetKey = RedisKeyConstants.buildUserNoteCollectZSetKey(userId);

        switch (noteCollectLuaResultEnum){
            // Redis 中布隆过滤器不存在
            case NOT_EXIST -> {
                // 从数据库中校验笔记是否被收藏，并异步初始化布隆过滤器，设置过期时间
                LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.eq(NoteCollectionDO::getUserId, userId)
                        .eq(NoteCollectionDO::getNoteId, noteId)
                        .eq(NoteCollectionDO::getStatus, 1)
                        .last("limit 1");
                Long count = noteCollectionDOMapper.selectCount(queryWrapper);

                // 保底1天+随机秒数
                long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);

                // 目标笔记已经被收藏
                if (count > 0) {
                    // 异步初始化布隆过滤器
                    threadPoolTaskExecutor.submit(() -> {
                        noteLikeFilterHelper.batchAddNoteCollect2BloomAndExpire(userId, expireSeconds, bloomUserNoteCollectListKey);
                    });
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_COLLECTED);
                }

                // 若目标笔记未被收藏，查询当前用户是否有收藏其他笔记，有则同步初始化布隆过滤器
                noteLikeFilterHelper.batchAddNoteCollect2BloomAndExpire(userId, expireSeconds, bloomUserNoteCollectListKey);

                // 添加当前收藏笔记 ID 到布隆过滤器中
                // Lua 脚本路径
                script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/bloom_add_note_collect_and_expire.lua")));
                // 返回值类型
                script.setResultType(Long.class);
                redisTemplate.execute(script, Collections.singletonList(bloomUserNoteCollectListKey), noteId, expireSeconds);
            }

            // 目标笔记已经被收藏 (可能存在误判，需要进一步确认)
            case NOTE_COLLECTED -> {

                // 校验 ZSet 列表中是否包含被收藏的笔记ID
                Double score = redisTemplate.opsForZSet().score(userNoteCollectZSetKey, noteId);

                if(Objects.nonNull(score)){
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_COLLECTED);
                }
                // 若 Score 为空，则表示 ZSet 收藏列表中不存在，查询数据库校验
                LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.eq(NoteCollectionDO::getUserId, userId)
                        .eq(NoteCollectionDO::getNoteId, noteId)
                        .eq(NoteCollectionDO::getStatus, 1)
                        .last("limit 1");
                Long count = noteCollectionDOMapper.selectCount(queryWrapper);
                if (count > 0) {
                    // 数据库里面有收藏记录，所以 Redis 中 ZSet 已过期被删除，需要重新异步初始化 ZSet
                    noteLikeFilterHelper.asynInitUserNoteCollectsZSet(userId, userNoteCollectZSetKey);
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_COLLECTED);
                }
            }
        }

        // 3. 更新用户 ZSET 收藏列表
        LocalDateTime now = LocalDateTime.now();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/note_collect_check_and_update_zset.lua")));
        // 返回值类型
        script.setResultType(Long.class);

        // 执行 Lua 脚本，拿到返回结果
        result = redisTemplate.execute(script, Collections.singletonList(userNoteCollectZSetKey), noteId, DateUtils.localDateTime2Timestamp(now));

        // 若 ZSet 列表不存在，需要重新初始化
        if(Objects.equals(result, NOT_EXIST.getCode())){
            // 查询当前用户最新收藏的 300 篇笔记
            LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.select(NoteCollectionDO::getNoteId,NoteCollectionDO::getCreateTime)
                    .eq(NoteCollectionDO::getUserId, userId)
                    .eq(NoteCollectionDO::getStatus, 1)
                    .orderByDesc(NoteCollectionDO::getCreateTime)
                    .last("limit 300");
            List<NoteCollectionDO> noteCollectionDOList = noteCollectionDOMapper.selectList(queryWrapper);

            // 保底1天+随机秒数
            long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);

            DefaultRedisScript<Long> script2 = new DefaultRedisScript<>();
            // Lua 脚本路径
            script2.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/batch_add_note_collect_zset_and_expire.lua")));
            // 返回值类型
            script2.setResultType(Long.class);

            // 若数据库中存在历史收藏笔记，需要批量同步
            if(CollUtil.isNotEmpty(noteCollectionDOList)){
                // 构建 Lua 参数
                Object[] luaArgs = noteLikeFilterHelper.buildNoteCollectZSetLuaArgs(noteCollectionDOList, expireSeconds);

                redisTemplate.execute(script2, Collections.singletonList(userNoteCollectZSetKey), luaArgs);
                // 再次调用 note_collect_check_and_update_zset.lua 脚本，将当前收藏的笔记添加到 zset 中
                redisTemplate.execute(script, Collections.singletonList(userNoteCollectZSetKey), noteId, DateUtils.localDateTime2Timestamp(now));

            }
            else {
                // 若无历史收藏的笔记，则直接将当前收藏的笔记 ID 添加到 ZSet 中，随机过期时间
                List<Object> luaArgs = Lists.newArrayList();
                luaArgs.add(DateUtils.localDateTime2Timestamp(LocalDateTime.now())); // score：收藏时间戳
                luaArgs.add(noteId); // 当前收藏的笔记 ID
                luaArgs.add(expireSeconds); // 随机过期时间

                redisTemplate.execute(script2, Collections.singletonList(userNoteCollectZSetKey), luaArgs.toArray());
            }
        }

        // 4. 发送 MQ, 将收藏数据落库
        // 构建消息体 DTO
        CollectUnCollectNoteMqDTO collectUnCollectNoteMqDTO = CollectUnCollectNoteMqDTO.builder()
                .userId(userId)
                .noteId(noteId)
                .type(CollectUnCollectNoteTypeEnum.COLLECT.getCode()) // 收藏笔记
                .createTime(now)
                .noteCreatorId(creatorId) // 笔记发布者 ID
                .build();

        Message<String> message = buildTracedMqMessage(collectUnCollectNoteMqDTO);
        // 通过冒号连接, 可让 MQ 发送给主题 Topic 时，携带上标签 Tag
        String destination = MQConstants.TOPIC_COLLECT_OR_UN_COLLECT + ":" + MQConstants.TAG_COLLECT;

        String hashKey = String.valueOf(userId);

        // 异步发送顺序 MQ 消息，提升接口响应速度
        rocketMQTemplate.asyncSendOrderly(destination, message, hashKey, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【笔记收藏】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【笔记收藏】MQ 发送异常: ", throwable);
            }
        });

        return Response.success();
    }

    public Response<Void> unCollectNote(UnCollectNoteReqDTO unCollectNoteReqDTO) {
        // 笔记ID
        Long noteId = unCollectNoteReqDTO.getId();

        // 1. 校验笔记是否真实存在，若存在，则获取发布者用户 ID
        Long creatorId = noteQueryService.checkNoteIsExistAndGetCreatorId(noteId);

        // 2. 校验笔记是否被收藏过
        Long userId = LoginUserContextHolder.getUserId();
        // 布隆过滤器 Key
        String bloomUserNoteCollectListKey = RedisKeyConstants.buildBloomUserNoteCollectListKey(userId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/bloom_note_uncollect_check.lua")));
        // 返回值类型
        script.setResultType(Long.class);

        // 执行 Lua 脚本，拿到返回结果
        Long result = redisTemplate.execute(script, Collections.singletonList(bloomUserNoteCollectListKey), noteId);
        NoteUnCollectLuaResultEnum noteUnCollectLuaResultEnum = NoteUnCollectLuaResultEnum.valueOf(result);

        switch (noteUnCollectLuaResultEnum){
            // 布隆过滤器不存在
            case NOT_EXIST -> {
                // 异步初始化布隆过滤器
                threadPoolTaskExecutor.submit(() -> {
                    // 保底1天+随机秒数
                    long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);
                    noteLikeFilterHelper.batchAddNoteCollect2BloomAndExpire(userId, expireSeconds, bloomUserNoteCollectListKey);
                });
                LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.select(NoteCollectionDO::getNoteId)
                        .eq(NoteCollectionDO::getUserId, userId)
                        .eq(NoteCollectionDO::getNoteId, noteId)
                        .eq(NoteCollectionDO::getStatus, 1);
                // 从数据库中校验笔记是否被收藏
                Long count = noteCollectionDOMapper.selectCount(queryWrapper);
                // 未收藏，无法取消收藏操作，抛出业务异常
                if (count == 0) throw new BizException(ResponseCodeEnum.NOTE_NOT_COLLECTED);
            }
            // 布隆过滤器校验目标笔记未被收藏（判断绝对正确）
            case NOTE_NOT_COLLECTED -> throw new BizException(ResponseCodeEnum.NOTE_NOT_COLLECTED);
        }

        // 3. 删除 ZSET 中已收藏的笔记 ID
        // 能走到这里，说明布隆过滤器判断已收藏，直接删除 ZSET 中已收藏的笔记 ID
        // 用户收藏列表 ZSet Key
        String userNoteCollectZSetKey = RedisKeyConstants.buildUserNoteCollectZSetKey(userId);

        redisTemplate.opsForZSet().remove(userNoteCollectZSetKey, noteId);

        // 4. 发送 MQ, 数据更新落库
        // 构建消息体 DTO
        CollectUnCollectNoteMqDTO unCollectNoteMqDTO = CollectUnCollectNoteMqDTO.builder()
                .userId(userId)
                .noteId(noteId)
                .type(CollectUnCollectNoteTypeEnum.UN_COLLECT.getCode()) // 取消收藏笔记
                .createTime(LocalDateTime.now())
                .noteCreatorId(creatorId)
                .build();

        Message<String> message = buildTracedMqMessage(unCollectNoteMqDTO);
        // 通过冒号连接, 可让 MQ 发送给主题 Topic 时，携带上标签 Tag
        String destination = MQConstants.TOPIC_COLLECT_OR_UN_COLLECT + ":" + MQConstants.TAG_UN_COLLECT;

        String hashKey = String.valueOf(userId);

        // 异步发送顺序 MQ 消息，提升接口响应速度
        rocketMQTemplate.asyncSendOrderly(destination, message, hashKey, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【笔记取消收藏】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【笔记取消收藏】MQ 发送异常: ", throwable);
            }
        });

        return Response.success();
    }

    /** 当前是否同步落库（压测对照） */
    private boolean useSyncWrite() {
        return "sync".equalsIgnoreCase(likeMode);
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
