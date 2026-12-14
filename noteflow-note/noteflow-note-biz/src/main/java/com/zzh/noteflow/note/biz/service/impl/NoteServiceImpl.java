package com.zzh.noteflow.note.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.google.common.base.Preconditions;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.DateUtils;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.framework.common.util.NumberUtils;
import com.zzh.noteflow.count.vo.FindNoteCountsByIdRspVO;
import com.zzh.noteflow.note.biz.constant.MQConstants;
import com.zzh.noteflow.note.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.note.biz.convert.NoteConvert;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteCollectionDO;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteDO;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteLikeDO;
import com.zzh.noteflow.note.biz.domain.mapper.NoteCollectionDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.NoteDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.NoteLikeDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.TopicDOMapper;
import com.zzh.noteflow.note.biz.enums.*;
import com.zzh.noteflow.note.biz.model.dto.*;
import com.zzh.noteflow.note.biz.model.dto.mq.CollectUnCollectNoteMqDTO;
import com.zzh.noteflow.note.biz.model.dto.mq.LikeUnlikeNoteMqDTO;
import com.zzh.noteflow.note.biz.model.dto.mq.NoteOperateMqDTO;
import com.zzh.noteflow.note.biz.model.vo.FindNoteDetailRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindNoteIsLikedAndCollectedRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindPublishedNoteListRspVO;
import com.zzh.noteflow.note.biz.model.vo.NoteItemRspVO;
import com.zzh.noteflow.note.biz.rpc.CountRpcService;
import com.zzh.noteflow.note.biz.rpc.DistributedIdGeneratorRpcService;
import com.zzh.noteflow.note.biz.rpc.KeyValueRpcService;
import com.zzh.noteflow.note.biz.rpc.UserRpcService;
import com.zzh.noteflow.note.biz.service.NoteService;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.TransactionSendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.zzh.noteflow.note.biz.enums.NoteCollectLuaResultEnum.NOTE_COLLECTED;
import static com.zzh.noteflow.note.biz.enums.NoteCollectLuaResultEnum.NOT_EXIST;
import static com.zzh.noteflow.note.biz.enums.NoteUnCollectLuaResultEnum.NOTE_NOT_COLLECTED;

@Service
@Slf4j
public class NoteServiceImpl implements NoteService {
    @Resource
    private DistributedIdGeneratorRpcService distributedIdGeneratorRpcService;
    @Resource
    private KeyValueRpcService keyValueRpcService;
    @Resource
    private TopicDOMapper topicDOMapper;
    @Resource
    private NoteDOMapper noteDOMapper;
    @Resource
    private UserRpcService userRpcService;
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
    private CountRpcService countRpcService;


    /**
     * 笔记详情本地缓存
     */
    private static final Cache<Long, String> LOCAL_CACHE= Caffeine.newBuilder()
            .initialCapacity(10000) // 设置初始容量为 10000 个条目
            .maximumSize(10000) // 设置缓存的最大容量为 10000 个条目
            .expireAfterWrite(1, TimeUnit.HOURS) // 设置缓存条目在写入后 1 小时过期
            .build();

    /**
     * 缓存模式开关（压测用，配置项：noteflow.note.cache-mode）
     * none   - 不读不写缓存，每次请求都走数据库        （A 组：基准）
     * redis  - 只走 Redis，本地缓存不参与              （B 组：分布式缓存）
     * level2 - Caffeine + Redis 两级缓存（默认）      （C 组：两级缓存）
     */
    private static final String CACHE_MODE_NONE = "none";
    private static final String CACHE_MODE_REDIS = "redis";
    private static final String CACHE_MODE_LEVEL2 = "level2";

    @Value("${noteflow.note.cache-mode:level2}")
    private String cacheMode;

    /**
     * 查询方式开关（压测用，配置项：noteflow.note.parallel）
     * true  - CompletableFuture 并行调用用户服务、KV 服务（默认）
     * false - 串行：先查用户，再查正文（对照基准）
     */
    @Value("${noteflow.note.parallel:true}")
    private boolean parallelQuery;

    /**
     * 点赞状态校验方案（压测对比用，配置项：noteflow.note.like-check）
     * bloom  - Redis Bloom 过滤器（项目原方案，默认）
     * bitmap - Redis Roaring Bitmap（教程方案，64 位位图）
     */
    @Value("${noteflow.note.like-check:bloom}")
    private String likeCheck;

    /**
     * 点赞落库方式（压测对比用，配置项：noteflow.note.like-mode）
     * async - 写 Redis + 发送 MQ 异步落库（默认）
     * sync  - 请求内同步写 MySQL，不经过 MQ（对照基准）
     */
    @Value("${noteflow.note.like-mode:async}")
    private String likeMode;

    
    @Override
    public Response<Void> publishNote(PublishNoteReqDTO publishNoteReqDTO) {
        // 笔记类型
        Integer type = publishNoteReqDTO.getType();

        // 获取对应笔记类型的枚举
        NoteTypeEnum noteTypeEnum = NoteTypeEnum.valueOf(type);

        // 若非图文、视频，抛出业务业务异常
        if (Objects.isNull(noteTypeEnum)) {
            throw new BizException(ResponseCodeEnum.NOTE_TYPE_ERROR);
        }

        String imgUris = null;
        String videoUri = null;

        switch (noteTypeEnum) {
            case IMAGE_TEXT: // 图文笔记
                List<String> imgUriList = publishNoteReqDTO.getImgUris();
                // 校验图片是否为空
                Preconditions.checkArgument(CollUtil.isNotEmpty(imgUriList), "笔记图片不能为空");
                // 校验图片数量
                Preconditions.checkArgument(imgUriList.size() <= 8, "笔记图片不能多于 8 张");
                // 将图片链接拼接，以逗号分隔
                imgUris = StringUtils.join(imgUriList, ",");

                break;
            case VIDEO: // 视频笔记
                videoUri = publishNoteReqDTO.getVideoUri();
                // 校验视频链接是否为空
                Preconditions.checkArgument(StringUtils.isNotBlank(videoUri), "笔记视频不能为空");
                break;
            default:
                break;
        }

        // RPC: 调用分布式 ID 生成服务，生成笔记 ID
        String snowflakeIdId = distributedIdGeneratorRpcService.getSnowflakeId();
        // 笔记内容 UUID
        String contentUuid = null;


        // 笔记内容是否为空，默认值为 true，即空
        Boolean isContentEmpty = true;

        // 笔记内容
        String content = publishNoteReqDTO.getContent();

        // 若用户填写了笔记内容
        if (StringUtils.isNotBlank(content)) {
            // 内容是否为空，置为 false，即不为空
            isContentEmpty = false;
            // 生成笔记内容 UUID
            contentUuid = UUID.randomUUID().toString();
            // RPC: 调用 KV 键值服务，存储短文本
            /*boolean isSavedSuccess = keyValueRpcService.saveNoteContent(contentUuid, content);

            // 若存储失败，抛出业务异常，提示用户发布笔记失败
            if (!isSavedSuccess) {
                throw new BizException(ResponseCodeEnum.NOTE_PUBLISH_FAIL);
            }*/
        }

        // 话题
        Long topicId = publishNoteReqDTO.getTopicId();
        String topicName = null;
        if (Objects.nonNull(topicId)) {
            // 获取话题名称
            topicName = topicDOMapper.selectNameByPrimaryKey(topicId);
        }

        // 发布者用户 ID
        Long creatorId = LoginUserContextHolder.getUserId();

        // 构建笔记 DO 对象
        NoteDO noteDO = NoteDO.builder()
                .id(Long.valueOf(snowflakeIdId))
                .isContentEmpty(isContentEmpty)
                .creatorId(creatorId)
                .imgUris(imgUris)
                .title(publishNoteReqDTO.getTitle())
                .topicId(publishNoteReqDTO.getTopicId())
                .topicName(topicName)
                .type(type)
                .visible(NoteVisibleEnum.PUBLIC.getCode())
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .status(NoteStatusEnum.NORMAL.getCode())
                .isTop(Boolean.FALSE)
                .videoUri(videoUri)
                .contentUuid(contentUuid)
                .build();

        // 若笔记正文未填写，不用发事务消息
        if(StringUtils.isBlank(content)){
            processPublishContentEmptyNote(creatorId, noteDO, snowflakeIdId);
            return Response.success();
        }

        // 发送事务消息
        // 构建消息内容
        PublishNoteDTO publishNoteDTO = NoteConvert.INSTANCE.convertDO2DTO(noteDO);
        publishNoteDTO.setContent(content);
        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(publishNoteDTO)).build();

        // 发送事务消息
        TransactionSendResult transactionSendResult = rocketMQTemplate.sendMessageInTransaction(MQConstants.TOPIC_PUBLISH_NOTE_TRANSACTION, message, null);

        log.info("## 事务消息发送结果: {}", transactionSendResult.getLocalTransactionState());

        return Response.success();
    }

    private void processPublishContentEmptyNote(Long creatorId, NoteDO noteDO, String snowflakeIdId) {
        // 删除个人主页 - 已发布笔记列表缓存
        // TODO: 应采取灵活的策略，如果是大V, 应该直接更新缓存，而不是直接删除；普通用户则可直接删除
        String publishedNoteListRedisKey = RedisKeyConstants.buildPublishedNoteListKey(creatorId);
        redisTemplate.delete(publishedNoteListRedisKey);

        // 笔记入库存储
        noteDOMapper.insert(noteDO);

        // 延迟双删：发送延迟消息
        sendDelayDeleteRedisPublishedNoteListCacheMQ(creatorId);

        // 发送 MQ
        // 构建消息体 DTO
        NoteOperateMqDTO noteOperateMqDTO = NoteOperateMqDTO.builder()
                .creatorId(creatorId)
                .noteId(Long.valueOf(snowflakeIdId))
                .type(NoteOperateEnum.PUBLISH.getCode()) // 发布笔记
                .build();

        // 构建消息对象，并将 DTO 转成 Json 字符串设置到消息体中
        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(noteOperateMqDTO)).build();

        // 通过冒号连接, 可让 MQ 发送给主题 Topic 时，携带上标签 Tag
        String destination = MQConstants.TOPIC_NOTE_OPERATE + ":" + MQConstants.TAG_NOTE_PUBLISH;

        // 异步发送 MQ 消息，提升接口响应速度
        rocketMQTemplate.asyncSend(destination, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【笔记发布】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【笔记发布】MQ 发送异常: ", throwable);
            }
        });
    }

    private void sendDelayDeleteRedisPublishedNoteListCacheMQ(Long userId) {
        Message<String> message = MessageBuilder.withPayload(String.valueOf(userId))
                .build();

        rocketMQTemplate.asyncSend(MQConstants.TOPIC_DELAY_DELETE_PUBLISHED_NOTE_LIST_REDIS_CACHE, message,
                new SendCallback() {
                    @Override
                    public void onSuccess(SendResult sendResult) {
                        log.info("## 延时删除 Redis 已发布笔记列表缓存消息发送成功...");
                    }

                    @Override
                    public void onException(Throwable e) {
                        log.error("## 延时删除 Redis 已发布笔记列表缓存消息发送失败...", e);
                    }
                },
                3000, // 超时时间
                1 // 延迟级别，1 表示延时 1s
        );
    }

    @SneakyThrows
    @Override
    public Response<FindNoteDetailRspVO> findNoteDetail(FindNoteDetailReqDTO findNoteDetailReqDTO) {
        // 查询的笔记 ID
        Long noteId = findNoteDetailReqDTO.getId();
        // 当前登录用户
        Long userId = LoginUserContextHolder.getUserId();

        // 压测开关：决定本次请求走哪层缓存
        boolean useLocalCache = CACHE_MODE_LEVEL2.equalsIgnoreCase(cacheMode);
        boolean useRedisCache = useLocalCache || CACHE_MODE_REDIS.equalsIgnoreCase(cacheMode);

        // 先从本地缓存中查询（仅 C 组）
        if (useLocalCache) {
            String findNoteDetailRspVOStrLocalCache = LOCAL_CACHE.getIfPresent(noteId);
            if (StringUtils.isNotBlank(findNoteDetailRspVOStrLocalCache)) {
                FindNoteDetailRspVO findNoteDetailRspVO = JsonUtils.parseObject(findNoteDetailRspVOStrLocalCache, FindNoteDetailRspVO.class);
                log.info("==> 命中了本地缓存；{}", findNoteDetailRspVOStrLocalCache);
                // 可见性校验
                checkNoteVisibleFromVO(userId, findNoteDetailRspVO);
                return Response.success(findNoteDetailRspVO);
            }
        }

        // 从 Redis 缓存中获取（B、C 组）
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        if (useRedisCache) {
            String noteDetailJson = (String) redisTemplate.opsForValue().get(noteDetailRedisKey);

            // 若缓存中有该笔记的数据，则直接返回
            if (StringUtils.isNotBlank(noteDetailJson)) {
                FindNoteDetailRspVO findNoteDetailRspVO = JsonUtils.parseObject(noteDetailJson, FindNoteDetailRspVO.class);
                // 异步线程中将笔记详情回填本地缓存（仅 C 组）
                if (useLocalCache) {
                    threadPoolTaskExecutor.submit(() -> LOCAL_CACHE.put(noteId,
                            Objects.isNull(findNoteDetailRspVO) ? "null" : JsonUtils.toJsonString(findNoteDetailRspVO)));
                }
                // 可见性校验
                checkNoteVisibleFromVO(userId, findNoteDetailRspVO);
                return Response.success(findNoteDetailRspVO);
            }
        }

        // 若 Redis 缓存中获取不到，则走数据库查询
        // 查询笔记
        LambdaQueryWrapper<NoteDO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(NoteDO::getStatus, NoteStatusEnum.NORMAL.getCode());
        queryWrapper.eq(NoteDO::getId, noteId);
        NoteDO noteDO = noteDOMapper.selectOne(queryWrapper);

        // 若该笔记不存在，则抛出业务异常
        if (Objects.isNull(noteDO)) {
            if (useRedisCache) {
                threadPoolTaskExecutor.execute(() -> {
                    // 防止缓存穿透，将空数据存入 Redis 缓存 (过期时间不宜设置过长)
                    // 保底1分钟 + 随机秒数
                    long expireSeconds = 60 + RandomUtil.randomInt(60);
                    redisTemplate.opsForValue().set(noteDetailRedisKey, "null", expireSeconds, TimeUnit.SECONDS);
                });
            }
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }


        // 笔记可见性
        Integer visible = noteDO.getVisible();
        // 可见性校验
        checkNoteVisible(visible, userId, noteDO.getCreatorId());

        // 查询方式开关：并行 / 串行（压测对照用）
        // 笔记创建者 ID
        Long creatorId = noteDO.getCreatorId();
        // 笔记正文是否非空
        boolean hasContent = Objects.equals(noteDO.getIsContentEmpty(), Boolean.FALSE);

        FindNoteDetailRspVO findNoteDetailRspVO;
        if (parallelQuery) {
            // RPC: 异步调用用户服务，获取笔记创建者信息
            CompletableFuture<FindUserByIdRspVO> userResultFuture = CompletableFuture.supplyAsync(
                    () -> userRpcService.findById(creatorId), threadPoolTaskExecutor);

            // RPC: 异步调用 KV 存储服务，获取笔记内容
            CompletableFuture<String> contentResultFuture = CompletableFuture.completedFuture(null);
            if (hasContent) {
                contentResultFuture = CompletableFuture.supplyAsync(
                        () -> keyValueRpcService.findNoteContent(noteDO.getContentUuid()), threadPoolTaskExecutor);
            }
            CompletableFuture<String> finalContentResultFuture = contentResultFuture;

            // 等待两个任务都完成后，合并结果
            findNoteDetailRspVO = CompletableFuture
                    .allOf(userResultFuture, contentResultFuture)
                    .thenApply(s -> buildNoteDetailRspVO(noteDO,
                            userResultFuture.join(), finalContentResultFuture.join()))
                    .get();
        } else {
            // 串行：先查用户信息，再查笔记正文，两次 RPC 首尾相接
            FindUserByIdRspVO findUserByIdRspVO = userRpcService.findById(creatorId);
            String content = hasContent ? keyValueRpcService.findNoteContent(noteDO.getContentUuid()) : null;
            findNoteDetailRspVO = buildNoteDetailRspVO(noteDO, findUserByIdRspVO, content);
        }


        // 异步线程中将笔记详情存入 Redis（B、C 组）
        if (useRedisCache) {
            threadPoolTaskExecutor.submit(() -> {
                String noteDetailJson1 = JsonUtils.toJsonString(findNoteDetailRspVO);
                // 过期时间（保底1天 + 随机秒数，将缓存过期时间打散，防止同一时间大量缓存失效，导致数据库压力太大）
                long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);
                redisTemplate.opsForValue().set(noteDetailRedisKey, noteDetailJson1, expireSeconds, TimeUnit.SECONDS);
            });
        }

        return Response.success(findNoteDetailRspVO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Response<Void> updateNote(UpdateNoteReqDTO updateNoteReqDTO) {
        // 笔记 ID
        Long noteId = updateNoteReqDTO.getId();
        // 笔记类型
        Integer type = updateNoteReqDTO.getType();
        // 获取对应类型的枚举
        NoteTypeEnum noteTypeEnum = NoteTypeEnum.valueOf(type);

        // 若非图文、视频，抛出业务业务异常
        if(Objects.isNull(noteTypeEnum)){
            throw new BizException(ResponseCodeEnum.NOTE_TYPE_ERROR);
        }

        String imgUris=null;
        String videoUri=null;
        switch (noteTypeEnum){
            case IMAGE_TEXT: // 图文笔记
                List<String> imgUriList = updateNoteReqDTO.getImgUris();
                // 校验图片是否为空
                Preconditions.checkArgument(CollUtil.isNotEmpty(imgUriList), "笔记图片不能为空");
                // 校验图片数量
                Preconditions.checkArgument(imgUriList.size()<=8,"笔记图片不能多于 8 张");
                imgUris= StringUtils.join(imgUriList, ",");
                break;

            case VIDEO: // 视频笔记
                videoUri= updateNoteReqDTO.getVideoUri();
                // 校验视频链接是否为空
                Preconditions.checkArgument(StringUtils.isNotBlank(videoUri),"笔记视频不能为空");
                break;
            default:
                break;
        }

        // 当前登录用户 ID
        Long currUserId = LoginUserContextHolder.getUserId();
        NoteDO selectNoteDO = noteDOMapper.selectById(noteId);

        // 笔记不存在
        if (Objects.isNull(selectNoteDO)) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        // 判断权限：非笔记发布者不允许更新笔记
        if (!Objects.equals(currUserId, selectNoteDO.getCreatorId())) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_OPERATE);
        }

        // 话题
        Long topicId = updateNoteReqDTO.getTopicId();
        String topicName = null;
        if(Objects.nonNull(topicId)){
            topicName= topicDOMapper.selectNameByPrimaryKey(topicId);
        }
        // 判断一下提交的话题, 是否是真实存在的
        if ((StringUtils.isBlank(topicName))){
            throw new BizException(ResponseCodeEnum.TOPIC_NOT_FOUND);
        }

        // 删除 Redis 缓存
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        redisTemplate.delete(noteDetailRedisKey);

        // 更新笔记元数据表 t_note
        String content = updateNoteReqDTO.getContent();
        NoteDO noteDO = NoteDO.builder()
                .id(noteId)
                .title(updateNoteReqDTO.getTitle())
                .isContentEmpty(StringUtils.isBlank(content))
                .topicId(topicId)
                .topicName(topicName)
                .type(type)
                .imgUris(imgUris)
                .videoUri(videoUri)
                .updateTime(LocalDateTime.now())
                .build();

        noteDOMapper.updateById(noteDO);

        // 一致性保证：延迟双删策略
        // 异步发送延时消息
        sendDelayDeleteRedisNoteCacheMQ(Arrays.asList(noteId, currUserId));


        // 删除本地缓存
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE,noteId);//表示同步发送 MQ
        log.info("====> MQ：删除笔记本地缓存发送成功...");

        LambdaQueryWrapper<NoteDO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(NoteDO::getStatus, NoteStatusEnum.NORMAL.getCode());
        queryWrapper.eq(NoteDO::getId, noteId);

        // 笔记内容更新
        // 查询此篇笔记内容对应的 UUID
        NoteDO noteDO1 = noteDOMapper.selectOne(queryWrapper);

        String contentUuid = noteDO1.getContentUuid();

        // 笔记内容是否更新成功
        boolean isUpdateContentSuccess = false;
        if(StringUtils.isBlank(content)){
            // 若笔记内容为空，则删除 K-V 存储
            isUpdateContentSuccess = keyValueRpcService.deleteNoteContent(contentUuid);
        }
        else {
            // 若将无内容的笔记，更新为了有内容的笔记，需要重新生成 UUID
            contentUuid = StringUtils.isBlank(contentUuid) ? UUID.randomUUID().toString() : contentUuid;
            // 调用 K-V 更新短文本
            isUpdateContentSuccess = keyValueRpcService.saveNoteContent(contentUuid, content);
        }

        // 如果更新失败，抛出业务异常，回滚事务
        if(!isUpdateContentSuccess){
            throw new BizException(ResponseCodeEnum.NOTE_UPDATE_FAIL);
        }

        return Response.success();
    }

    private void sendDelayDeleteRedisNoteCacheMQ(List<Long> noteIdAndUserId) {
        //构建消息对象将笔记 ID（Long 类型）转换为字符串作为消息体
        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(noteIdAndUserId)).build();
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_DELAY_DELETE_NOTE_REDIS_CACHE//异步发送 主题
                ,message// 消息对象
                ,new SendCallback() {// 发送结果的回调处理
                    @Override
                    public void onSuccess(SendResult sendResult) {//消息发送成功时触发
                        log.info("## 延时删除 Redis 笔记缓存消息发送成功...");
                    }

                    @Override
                    public void onException(Throwable throwable) {
                        log.error("## 延时删除 Redis 笔记缓存消息发送失败...", throwable);
                    }
                },
                3000, // 超时时间(毫秒)
                1 // 延迟级别，1 表示延时 1s
        );
    }

    /**
     * 删除本地笔记缓存
     * @param noteId
     */
    @Override
    public void deleteNoteLocalCache(Long noteId) {
        LOCAL_CACHE.invalidate(noteId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Response<Void> deleteNote(DeleteNoteReqDTO deleteNoteReqDTO) {
        // 笔记 ID
        Long noteId = deleteNoteReqDTO.getId();

        NoteDO selectNoteDO = noteDOMapper.selectById(noteId);

        // 笔记不存在
        if (Objects.isNull(selectNoteDO)) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        // 判断权限：非笔记发布者不允许更新笔记
        Long currUserId = LoginUserContextHolder.getUserId();
        if (!Objects.equals(currUserId, selectNoteDO.getCreatorId())) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_OPERATE);
        }

        // 删除缓存
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        String publishedNoteListRedisKey = RedisKeyConstants.buildPublishedNoteListKey(currUserId);
        redisTemplate.delete(Arrays.asList(noteDetailRedisKey, publishedNoteListRedisKey));

        // 逻辑删除
        NoteDO noteDO = NoteDO.builder()
                .id(noteId)
                .status(NoteStatusEnum.DELETED.getCode())
                .updateTime(LocalDateTime.now())
                .build();

        int count = noteDOMapper.updateById(noteDO);

        // 延迟双删
        sendDelayDeleteRedisNoteCacheMQ(Arrays.asList(noteId, currUserId));

        // 若影响的行数为 0，则表示该笔记不存在
        if(count==0){
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }


        // 同步发送广播模式 MQ，将所有实例中的本地缓存都删除掉
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, noteId);
        log.info("====> MQ：删除笔记本地缓存发送成功...");

        // 发送 MQ
        // 构建消息体 DTO
        NoteOperateMqDTO noteOperateMqDTO = NoteOperateMqDTO.builder()
                .creatorId(selectNoteDO.getCreatorId())
                .noteId(noteId)
                .type(NoteOperateEnum.DELETE.getCode()) // 删除笔记
                .build();

        // 构建消息对象，并将 DTO 转成 Json 字符串设置到消息体中
        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(noteOperateMqDTO))
                .build();

        // 通过冒号连接, 可让 MQ 发送给主题 Topic 时，携带上标签 Tag
        String destination = MQConstants.TOPIC_NOTE_OPERATE + ":" + MQConstants.TAG_NOTE_DELETE;

        // 异步发送 MQ 消息，提升接口响应速度
        rocketMQTemplate.asyncSend(destination, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【笔记删除】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【笔记删除】MQ 发送异常: ", throwable);
            }
        });

        return Response.success();
    }

    @Override
    public Response<Void> visibleOnlyMe(UpdateNoteVisibleOnlyMeReqDTO updateNoteVisibleOnlyMeReqDTO) {
        // 笔记 ID
        Long noteId = updateNoteVisibleOnlyMeReqDTO.getId();

        NoteDO selectNoteDO = noteDOMapper.selectById(noteId);

        // 笔记不存在
        if (Objects.isNull(selectNoteDO)) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        // 判断权限：非笔记发布者不允许更新笔记
        Long currUserId = LoginUserContextHolder.getUserId();
        if (!Objects.equals(currUserId, selectNoteDO.getCreatorId())) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_OPERATE);
        }

        // 构建更新 DO 实体类
        NoteDO noteDO = NoteDO.builder()
                .id(noteId)
                .visible(NoteVisibleEnum.PRIVATE.getCode())// 可见性设置为仅对自己可见
                .updateTime(LocalDateTime.now())
                .build();

        UpdateWrapper<NoteDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("id", noteId)
                .eq("status", NoteStatusEnum.NORMAL.getCode());

        // 执行更新 SQL
        int count = noteDOMapper.update(noteDO, updateWrapper);

        // 若影响的行数为 0，则表示该笔记无法修改为仅自己可见
        if (count == 0) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_VISIBLE_ONLY_ME);
        }

        // 删除 Redis 缓存
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        redisTemplate.delete(noteDetailRedisKey);

        // 同步发送广播模式 MQ，将所有实例中的本地缓存都删除掉
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, noteId);
        log.info("====> MQ：删除笔记本地缓存发送成功...");

        return Response.success();
    }

    @Override
    public Response<Void> topNote(TopNoteReqDTO topNoteReqDTO) {
        // 笔记 ID
        Long noteId = topNoteReqDTO.getId();

        // 是否置顶
        Boolean isTop = topNoteReqDTO.getIsTop();

        // 当前登录用户 ID
        Long currUserId = LoginUserContextHolder.getUserId();

        // 构建置顶/取消置顶 DO 实体类
        NoteDO noteDO = NoteDO.builder()
                .id(noteId)
                .isTop(isTop)
                .updateTime(LocalDateTime.now())
                .creatorId(currUserId) // 只有笔记所有者，才能置顶/取消置顶笔记
                .build();

        UpdateWrapper<NoteDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("id", noteId)
                .eq("creator_id", currUserId);

        int count = noteDOMapper.update(noteDO, updateWrapper);

        if(count==0){
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        // 删除 Redis 缓存
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        redisTemplate.delete(noteDetailRedisKey);

        // 同步发送广播模式 MQ，将所有实例中的本地缓存都删除掉
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, noteId);
        log.info("====> MQ：删除笔记本地缓存发送成功...");

        return Response.success();
    }

    @Override
    public Response<Void> likeNote(LikeNoteReqDTO likeNoteReqDTO) {
        // 笔记ID
        Long noteId = likeNoteReqDTO.getId();

        // 1. 校验笔记是否真实存在，若存在，则获取发布者用户 ID
        Long creatorId = checkNoteIsExistAndGetCreatorId(noteId);

        // 2. 布隆过滤器快速判断是否已点赞
        // 当前登录用户ID
        Long userId = LoginUserContextHolder.getUserId();
        // 点赞状态过滤器 Key（Bloom / Roaring Bitmap 由配置 like-check 决定）
        String userNoteLikeFilterKey = buildUserNoteLikeFilterKey(userId);

        DefaultRedisScript<Long>script=new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource(likeCheckLuaPath())));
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
                            batchAddNoteLike2FilterAndExpire(userId, expireSeconds, userNoteLikeFilterKey));
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_LIKED);
                }

                // 若目标笔记未被点赞，查询当前用户是否有点赞其他笔记，有则同步初始化布隆过滤器
                batchAddNoteLike2FilterAndExpire(userId, expireSeconds, userNoteLikeFilterKey);

                // 若数据库中也没有目标笔记点赞记录，说明该用户还未点赞过目标笔记
                // 直接加入布隆过滤器 依赖上一步的结果 必须等初始化完成
                script.setScriptSource(new ResourceScriptSource(new ClassPathResource(likeAddLuaPath())));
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
                    asynInitUserNoteLikesZSet(userId, userNoteLikeZSetKey);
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
                Object[] luaArgs = buildNoteLikeZSetLuaArgs(noteLikeDOS, expireSeconds);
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

        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(likeUnlikeNoteMqDTO)).build();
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
    @Override
    public Response<Void> unlikeNote(UnlikeNoteReqDTO unlikeNoteReqDTO) {
        // 笔记ID
        Long noteId = unlikeNoteReqDTO.getId();

        // 1. 校验笔记是否真实存在，若存在，则获取发布者用户 ID
        Long creatorId = checkNoteIsExistAndGetCreatorId(noteId);

        // 2. 校验笔记是否被点赞过
        Long userId = LoginUserContextHolder.getUserId();

        // 点赞状态过滤器 Key（Bloom / Roaring Bitmap 由配置 like-check 决定）
        String userNoteLikeFilterKey = buildUserNoteLikeFilterKey(userId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource(unlikeCheckLuaPath())));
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
                batchAddNoteLike2FilterAndExpire(userId, expireSeconds, userNoteLikeFilterKey);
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
        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(likeUnlikeNoteMqDTO)).build();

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

    @Override
    public Response<Void> collectNote(CollectNoteReqDTO collectNoteReqDTO) {
        // 笔记ID
        Long noteId = collectNoteReqDTO.getId();

        // 1. 校验笔记是否真实存在，若存在，则获取发布者用户 ID
        Long creatorId = checkNoteIsExistAndGetCreatorId(noteId);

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
                        batchAddNoteCollect2BloomAndExpire(userId, expireSeconds, bloomUserNoteCollectListKey);
                    });
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_COLLECTED);
                }

                // 若目标笔记未被收藏，查询当前用户是否有收藏其他笔记，有则同步初始化布隆过滤器
                batchAddNoteCollect2BloomAndExpire(userId, expireSeconds, bloomUserNoteCollectListKey);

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
                    asynInitUserNoteCollectsZSet(userId, userNoteCollectZSetKey);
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
                Object[] luaArgs = buildNoteCollectZSetLuaArgs(noteCollectionDOList, expireSeconds);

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

        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(collectUnCollectNoteMqDTO)).build();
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

    @Override
    public Response<Void> unCollectNote(UnCollectNoteReqDTO unCollectNoteReqDTO) {
        // 笔记ID
        Long noteId = unCollectNoteReqDTO.getId();

        // 1. 校验笔记是否真实存在，若存在，则获取发布者用户 ID
        Long creatorId = checkNoteIsExistAndGetCreatorId(noteId);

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
                    batchAddNoteCollect2BloomAndExpire(userId, expireSeconds, bloomUserNoteCollectListKey);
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

        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(unCollectNoteMqDTO)).build();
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

    /**
     * 查询笔记是否被点赞和收藏的接口
     * @param findNoteIsLikedAndCollectedReqDTO
     * @return
     */
    @Override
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
    @Override
    public Response<FindPublishedNoteListRspVO> findPublishedNoteList(FindPublishedNoteListReqDTO findPublishedNoteListReqDTO) {
        // 目标用户ID
        Long userId = findPublishedNoteListReqDTO.getUserId();
        // 游标
        Long cursor = findPublishedNoteListReqDTO.getCursor();

        // 优先查询缓存
        // 构建 Redis Key
        String publishedNoteListRedisKey = RedisKeyConstants.buildPublishedNoteListKey(userId);
        // 若游标为空，表示查询的是第一页
        if(Objects.isNull(cursor)){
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

        // 缓存无，则查询数据库
        List<NoteDO> noteDOS = noteDOMapper.selectPublishedNoteListByUserIdAndCursor(userId, cursor);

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

            // 构建返回结果：笔记列表 + 下一页游标（最早的ID = 下一页开始位置）
            findPublishedNoteListRspVO = FindPublishedNoteListRspVO.builder()
                    .notes(noteVOS)
                    .nextCursor(earliestNoteId.orElse(null))
                    .build();

            // 同步第一页已发布笔记到 Redis
            if (Objects.isNull(cursor)) {
                syncFirstPagePublishedNoteList2Redis(noteVOS, publishedNoteListRedisKey);
            }
        }

        return Response.success(findPublishedNoteListRspVO);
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
        String userNoteLikeFilterKey = buildUserNoteLikeFilterKey(loginUserId);
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource(likeBatchGetLuaPath())));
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
                batchAddNoteLike2FilterAndExpire(loginUserId, expireSeconds, userNoteLikeFilterKey);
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
                        asynInitUserNoteLikesZSet(loginUserId, userNoteLikeZSetKey);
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
        // 异步同步缓存
        threadPoolTaskExecutor.submit(() -> {
            // 过期时间，一小时以内（保底30分钟+随机秒数）
            long expireSeconds = 60*30 + RandomUtil.randomInt(60*30);
            redisTemplate.opsForValue()
                    .set(publishedNoteListRedisKey, JsonUtils.toJsonString(noteVOS), expireSeconds, TimeUnit.SECONDS);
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
                        batchAddNoteCollect2BloomAndExpire(currUserId, expireSeconds, bloomUserNoteCollectListKey);
                    });
                    isCollected = true;
                }
                // 若目标笔记未被收藏，查询当前用户是否有收藏其他笔记，有则同步初始化布隆过滤器
                batchAddNoteCollect2BloomAndExpire(currUserId, expireSeconds, bloomUserNoteCollectListKey);

            }

            // 目标笔记已经被收藏 (可能存在误判，需要进一步确认)
            case NOTE_COLLECTED -> {

                // 校验 ZSet 列表中是否包含被收藏的笔记ID
                Double score = redisTemplate.opsForZSet().score(userNoteCollectZSetKey, noteId);

                if (Objects.nonNull(score)) {
                    isCollected = true;
                }
                // 若 Score 为空，则表示 ZSet 收藏列表中不存在，查询数据库校验
                LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.eq(NoteCollectionDO::getUserId, currUserId)
                        .eq(NoteCollectionDO::getNoteId, noteId)
                        .eq(NoteCollectionDO::getStatus, 1)
                        .last("limit 1");
                Long count = noteCollectionDOMapper.selectCount(queryWrapper);
                if (count > 0) {
                    // 数据库里面有收藏记录，所以 Redis 中 ZSet 已过期被删除，需要重新异步初始化 ZSet
                    asynInitUserNoteCollectsZSet(currUserId, userNoteCollectZSetKey);
                    isCollected = true;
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
        String userNoteLikeFilterKey = buildUserNoteLikeFilterKey(currUserId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource(likeOnlyCheckLuaPath())));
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
                            batchAddNoteLike2FilterAndExpire(currUserId, expireSeconds, userNoteLikeFilterKey));
                    isLiked = true;
                }

                // 若目标笔记未被点赞，查询当前用户是否有点赞其他笔记，有则同步初始化布隆过滤器
                batchAddNoteLike2FilterAndExpire(currUserId, expireSeconds, userNoteLikeFilterKey);

            }
            // 目标笔记已经被点赞 (可能存在误判，需要进一步确认)布隆过滤器不支持删除取消点赞但还在
            case NOTE_LIKED -> {//说明可能点赞过
                // 校验 ZSet 列表中是否包含被点赞的笔记ID

                // 获取指定 noteId 在 ZSet 中的分数
                Double score = redisTemplate.opsForZSet().score(userNoteLikeZSetKey, noteId);
                // 如果 score 不为 null，说明确实已点赞，抛出异常
                if(Objects.nonNull(score)){
                    isLiked = true;
                }

                // 若 Score 为空，则表示 ZSet 点赞列表中不存在 可能是布隆过滤器误判，实际未点赞
                //查询数据库校验
                LambdaQueryWrapper<NoteLikeDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.eq(NoteLikeDO::getUserId, currUserId)
                        .eq(NoteLikeDO::getNoteId, noteId)
                        .eq(NoteLikeDO::getStatus, 1)
                        .last("limit 1");
                Long count = noteLikeDOMapper.selectCount(queryWrapper);

                if(count > 0) {
                    // 数据库里面有点赞记录，而 Redis 中 ZSet 不存在，需要重新异步初始化 ZSet
                    asynInitUserNoteLikesZSet(currUserId, userNoteLikeZSetKey);
                    isLiked = true;
                }
            }
        }

        return isLiked;
    }

    /**
     * 异步初始化用户笔记收藏 ZSET
     * @param userId
     * @param userNoteCollectZSetKey
     */
    private void asynInitUserNoteCollectsZSet(Long userId, String userNoteCollectZSetKey) {
        threadPoolTaskExecutor.execute(() -> {
            // 判断用户笔记收藏 ZSET 是否存在
            boolean hasKey = redisTemplate.hasKey(userNoteCollectZSetKey);

            // 不存在，则重新初始化
            if(!hasKey){
                // 查询当前用户最新收藏的 300 篇笔记
                LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.select(NoteCollectionDO::getNoteId,NoteCollectionDO::getCreateTime)
                        .eq(NoteCollectionDO::getUserId, userId)
                        .eq(NoteCollectionDO::getStatus, 1)
                        .orderByDesc(NoteCollectionDO::getCreateTime)
                        .last("limit 300");
                List<NoteCollectionDO> noteCollectionDOS = noteCollectionDOMapper.selectList(queryWrapper);

                if(CollUtil.isNotEmpty(noteCollectionDOS)){
                    // 保底1天+随机秒数
                    long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);
                    // 构建 Lua 参数
                    Object[] luaArgs = buildNoteCollectZSetLuaArgs(noteCollectionDOS, expireSeconds);

                    DefaultRedisScript<Long> script2 = new DefaultRedisScript<>();
                    // Lua 脚本路径
                    script2.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/batch_add_note_collect_zset_and_expire.lua")));
                    // 返回值类型
                    script2.setResultType(Long.class);
                    redisTemplate.execute(script2, Collections.singletonList(userNoteCollectZSetKey), luaArgs);
                }
            }
        });
    }

    private Object[] buildNoteCollectZSetLuaArgs(List<NoteCollectionDO> noteCollectionDOS, long expireSeconds) {
        int argsLength = noteCollectionDOS.size() * 2 + 1; // 每个笔记收藏关系有 2 个参数（score 和 value），最后再跟一个过期时间
        Object[] luaArgs = new Object[argsLength];
        int i=0;
        for (NoteCollectionDO noteCollectionDO : noteCollectionDOS) {
            luaArgs[i]=DateUtils.localDateTime2Timestamp(noteCollectionDO.getCreateTime());// 收藏时间作为 score
            luaArgs[i + 1] = noteCollectionDO.getNoteId();          // 笔记ID 作为 ZSet value
            i += 2;
        }
        luaArgs[argsLength - 1] = expireSeconds; // 最后一个参数是 ZSet 的过期时间
        return luaArgs;
    }

    private void batchAddNoteCollect2BloomAndExpire(Long userId, long expireSeconds, String bloomUserNoteCollectListKey) {
        try {
            // 批量查询用户收藏的笔记 ID 全量同步一下，并设置过期时间
            LambdaQueryWrapper<NoteCollectionDO> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.select(NoteCollectionDO::getNoteId)
                    .eq(NoteCollectionDO::getUserId, userId)
                    .eq(NoteCollectionDO::getStatus, 1);
            List<NoteCollectionDO> noteCollectionDOS = noteCollectionDOMapper.selectList(queryWrapper);

            if(CollUtil.isNotEmpty(noteCollectionDOS)){
                DefaultRedisScript<Long> script = new DefaultRedisScript<>();
                // Lua 脚本路径
                script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/bloom_batch_add_note_collect_and_expire.lua")));
                // 返回值类型
                script.setResultType(Long.class);

                // 构建 Lua 参数
                List<Object> luaArgs = Lists.newArrayList();
                noteCollectionDOS.forEach(noteCollectionDO -> luaArgs.add(noteCollectionDO.getNoteId()));// 将每个收藏的笔记 ID 传入
                luaArgs.add(expireSeconds);  // 最后一个参数是过期时间（秒）
                redisTemplate.execute(script, Collections.singletonList(bloomUserNoteCollectListKey), luaArgs.toArray());
            }
        } catch (Exception e) {
            log.error("## 异步初始化【笔记收藏】布隆过滤器异常: ", e);
        }
    }

    /**
     * 异步初始化用户点赞笔记 ZSet
     * @param userId
     * @param userNoteLikeZSetKey
     */
    private void asynInitUserNoteLikesZSet(Long userId, String userNoteLikeZSetKey) {
        threadPoolTaskExecutor.execute(() -> {
            // 判断用户笔记点赞 ZSET 是否存在
            boolean hasKey = redisTemplate.hasKey(userNoteLikeZSetKey);

            // 不存在，则重新初始化
            if (!hasKey) {
                // 查询当前用户最新点赞的 100 篇笔记
                List<NoteLikeDO> noteLikeDOS = noteLikeDOMapper.selectLikedByUserIdAndLimit(userId, 100);
                if (CollUtil.isNotEmpty(noteLikeDOS)) {
                    // 保底1天+随机秒数
                    long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);
                    // 构建 Lua 参数
                    Object[] luaArgs = buildNoteLikeZSetLuaArgs(noteLikeDOS, expireSeconds);

                    DefaultRedisScript<Long> script2 = new DefaultRedisScript<>();
                    // Lua 脚本路径
                    script2.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/batch_add_note_like_zset_and_expire.lua")));
                    // 返回值类型
                    script2.setResultType(Long.class);

                    redisTemplate.execute(script2, Collections.singletonList(userNoteLikeZSetKey), luaArgs);
                }
            }
        });
    }


    /**
     * 构建 Lua 脚本参数
     * @param noteLikeDOS
     * @param expireSeconds
     * @return
     */
    private Object[] buildNoteLikeZSetLuaArgs(List<NoteLikeDO> noteLikeDOS, long expireSeconds) {
        int argsLength = noteLikeDOS.size() * 2 + 1;
        Object[] luaArgs = new Object[argsLength];
        int i=0;
        for (NoteLikeDO noteLikeDO : noteLikeDOS) {
            luaArgs[i] = DateUtils.localDateTime2Timestamp(noteLikeDO.getCreateTime());
            luaArgs[i+1] = noteLikeDO.getNoteId();
            i+=2;
        }
        luaArgs[argsLength-1] = expireSeconds;
        return luaArgs;
    }

    /**
     * 初始化布隆过滤器
     * @param userId
     * @param expireSeconds
     * @param userNoteLikeFilterKey
     */
    private void batchAddNoteLike2BloomAndExpire(Long userId, long expireSeconds, String filterKey) {
        batchAddNoteLike2BloomAndExpire(userId, expireSeconds, filterKey, "/lua/bloom_batch_add_note_like_and_expire.lua");
    }

    private void batchAddNoteLike2BloomAndExpire(Long userId, long expireSeconds, String filterKey, String luaPath) {
            try {
                // 全量同步一下，并设置过期时间
                LambdaQueryWrapper<NoteLikeDO> queryWrapper = new LambdaQueryWrapper<>();
                queryWrapper.select(NoteLikeDO::getNoteId)
                        .eq(NoteLikeDO::getUserId, userId)
                        .eq(NoteLikeDO::getStatus, 1);
                List<NoteLikeDO> noteLikeDOS = noteLikeDOMapper.selectList(queryWrapper);

                if (CollUtil.isNotEmpty(noteLikeDOS)) {
                    DefaultRedisScript<Long> script = new DefaultRedisScript<>();
                    // Lua 脚本路径
                    script.setScriptSource(new ResourceScriptSource(new ClassPathResource(luaPath)));
                    // 返回值类型
                    script.setResultType(Long.class);

                    // 构建 Lua 参数
                    List<Object> luaArgs = Lists.newArrayList();
                    noteLikeDOS.forEach(noteLikeDO -> luaArgs.add(noteLikeDO.getNoteId())); // 将每个点赞的笔记 ID 传入
                    luaArgs.add(expireSeconds);  // 最后一个参数是过期时间（秒）
                    redisTemplate.execute(script, Collections.singletonList(filterKey), luaArgs.toArray());
                }
            } catch (Exception e) {
                log.error("## 异步初始化布隆过滤器异常: ", e);
            }
    }

    /**
     * 校验笔记是否存在，若存在，则获取笔记的发布者 ID
     * @param noteId
     */
    private Long checkNoteIsExistAndGetCreatorId(Long noteId) {
        // 先从本地缓存校验
        String findNoteDetailRspVOStrLocalCache = LOCAL_CACHE.getIfPresent(noteId);
        // 解析 Json 字符串为 VO 对象
        FindNoteDetailRspVO findNoteDetailRspVO = JsonUtils.parseObject(findNoteDetailRspVOStrLocalCache, FindNoteDetailRspVO.class);

        // 若本地缓存没有
        if (Objects.isNull(findNoteDetailRspVO)){
            // 再从 Redis 中校验
            String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);

            String noteDetailJson = redisTemplate.opsForValue().get(noteDetailRedisKey);

            // 解析 Json 字符串为 VO 对象
            findNoteDetailRspVO = JsonUtils.parseObject(noteDetailJson, FindNoteDetailRspVO.class);

            // 都不存在，再查询数据库校验是否存在
            if(Objects.isNull(findNoteDetailRspVO)){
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

    /** 当前是否使用 Roaring Bitmap 校验点赞状态 */
    private boolean useBitmap() {
        return "bitmap".equalsIgnoreCase(likeCheck);
    }

    /** 当前是否同步落库（压测对照） */
    private boolean useSyncWrite() {
        return "sync".equalsIgnoreCase(likeMode);
    }

    /** 点赞状态过滤器的 Key（按用户维度） */
    private String buildUserNoteLikeFilterKey(Long userId) {
        return useBitmap() ? RedisKeyConstants.buildRBitmapUserNoteLikeListKey(userId)
                           : RedisKeyConstants.buildBloomUserNoteLikeListKey(userId);
    }

    /** 批量查询点赞状态的 Lua 脚本路径 */
    private String likeBatchGetLuaPath() {
        return useBitmap() ? "/lua/rbitmap_batch_get_note_liked.lua" : "/lua/bloom_batch_get_note_liked.lua";
    }

    /** 单条查询点赞状态的 Lua 脚本路径 */
    private String likeOnlyCheckLuaPath() {
        return useBitmap() ? "/lua/rbitmap_note_like_only_check.lua" : "/lua/bloom_note_like_only_check.lua";
    }

    /** 点赞校验 Lua 脚本路径 */
    private String likeCheckLuaPath() {
        return useBitmap() ? "/lua/rbitmap_note_like_check.lua" : "/lua/bloom_note_like_check.lua";
    }

    /** 取消点赞校验 Lua 脚本路径 */
    private String unlikeCheckLuaPath() {
        return useBitmap() ? "/lua/rbitmap_note_unlike_check.lua" : "/lua/bloom_note_unlike_check.lua";
    }

    /** 点赞写入 Lua 脚本路径 */
    private String likeAddLuaPath() {
        return useBitmap() ? "/lua/rbitmap_add_note_like_and_expire.lua" : "/lua/bloom_add_note_like_and_expire.lua";
    }

    /**
     * 批量初始化点赞状态过滤器（Bloom / Roaring Bitmap 通用，两个 Lua 的参数形态一致）
     */
    private void batchAddNoteLike2FilterAndExpire(Long userId, long expireSeconds, String filterKey) {
        batchAddNoteLike2BloomAndExpire(userId, expireSeconds, filterKey,
                useBitmap() ? "/lua/rbitmap_batch_add_note_like_and_expire.lua" : "/lua/bloom_batch_add_note_like_and_expire.lua");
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
