package com.zzh.noteflow.note.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.google.common.base.Preconditions;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.note.biz.constant.MQConstants;
import com.zzh.noteflow.note.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.note.biz.convert.NoteConvert;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteDO;
import com.zzh.noteflow.note.biz.domain.mapper.NoteDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.TopicDOMapper;
import com.zzh.noteflow.note.biz.enums.NoteOperateEnum;
import com.zzh.noteflow.note.biz.enums.NoteStatusEnum;
import com.zzh.noteflow.note.biz.enums.NoteTypeEnum;
import com.zzh.noteflow.note.biz.enums.NoteVisibleEnum;
import com.zzh.noteflow.note.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.note.biz.model.dto.DeleteNoteReqDTO;
import com.zzh.noteflow.note.biz.model.dto.PublishNoteDTO;
import com.zzh.noteflow.note.biz.model.dto.PublishNoteReqDTO;
import com.zzh.noteflow.note.biz.model.dto.TopNoteReqDTO;
import com.zzh.noteflow.note.biz.model.dto.UpdateNoteReqDTO;
import com.zzh.noteflow.note.biz.model.dto.UpdateNoteVisibleOnlyMeReqDTO;
import com.zzh.noteflow.note.biz.model.dto.mq.NoteOperateMqDTO;
import com.zzh.noteflow.note.biz.rpc.DistributedIdGeneratorRpcService;
import com.zzh.noteflow.note.biz.rpc.KeyValueRpcService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.LocalTransactionState;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.TransactionSendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * 笔记命令领域服务：负责笔记发布、更新、删除、仅自己可见与置顶写操作
 */
@Service
@Slf4j
public class NoteCommandService {

    @Resource
    private DistributedIdGeneratorRpcService distributedIdGeneratorRpcService;
    @Resource
    private KeyValueRpcService keyValueRpcService;
    @Resource
    private TopicDOMapper topicDOMapper;
    @Resource
    private NoteDOMapper noteDOMapper;
    @Resource
    private RedisTemplate<String, String> redisTemplate;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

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

        // 可见范围：未传默认公开可见，传值则校验合法枚举
        Integer visible = NoteVisibleEnum.PUBLIC.getCode();
        if (Objects.nonNull(publishNoteReqDTO.getVisible())) {
            NoteVisibleEnum visibleEnum = NoteVisibleEnum.valueOf(publishNoteReqDTO.getVisible());
            Preconditions.checkArgument(Objects.nonNull(visibleEnum), "笔记可见范围参数不合法");
            visible = visibleEnum.getCode();
        }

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
                .visible(visible)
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

        log.info("## 事务消息发送结果: {}", Objects.nonNull(transactionSendResult) ? transactionSendResult.getLocalTransactionState() : null);

        // 本地事务执行失败（回滚）时，向前端返回发布失败，避免静默返回成功
        if (Objects.isNull(transactionSendResult)
                || Objects.equals(transactionSendResult.getLocalTransactionState(), LocalTransactionState.ROLLBACK_MESSAGE)) {
            throw new BizException(ResponseCodeEnum.NOTE_PUBLISH_FAIL);
        }

        return Response.success();
    }

    private void processPublishContentEmptyNote(Long creatorId, NoteDO noteDO, String snowflakeIdId) {
        // 删除个人主页 - 已发布笔记列表缓存
        // 缓存一致性策略说明：当前统一采用“删缓存 + 延迟双删”避免原地改写缓存带来的并发覆盖复杂度；
        // 若后续大 V 发文引发高频回源抖动，可按粉丝量级阈值演进为原地增量更新首页列表缓存。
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

        // 笔记不存在或非正常状态
        if (Objects.isNull(selectNoteDO)
                || !Objects.equals(selectNoteDO.getStatus(), NoteStatusEnum.NORMAL.getCode())) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        // 判断权限：非笔记发布者不允许更新笔记
        if (!Objects.equals(currUserId, selectNoteDO.getCreatorId())) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_OPERATE);
        }

        // 话题
        Long topicId = updateNoteReqDTO.getTopicId();
        String topicName = null;
        if (Objects.nonNull(topicId)) {
            topicName = topicDOMapper.selectNameByPrimaryKey(topicId);
            // 判断一下提交的话题, 是否是真实存在的
            if (StringUtils.isBlank(topicName)) {
                throw new BizException(ResponseCodeEnum.TOPIC_NOT_FOUND);
            }
        }

        // 可选可见范围更新校验
        Integer targetVisible = null;
        if (Objects.nonNull(updateNoteReqDTO.getVisible())) {
            NoteVisibleEnum visibleEnum = NoteVisibleEnum.valueOf(updateNoteReqDTO.getVisible());
            Preconditions.checkArgument(Objects.nonNull(visibleEnum), "笔记可见范围参数不合法");
            targetVisible = visibleEnum.getCode();
        }

        // 删除 Redis 缓存（同步清理笔记详情；若变更可见范围则一并清理个人主页公开列表缓存）
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        if (Objects.nonNull(targetVisible)) {
            String publishedNoteListRedisKey = RedisKeyConstants.buildPublishedNoteListKey(currUserId);
            redisTemplate.delete(Arrays.asList(noteDetailRedisKey, publishedNoteListRedisKey));
        } else {
            redisTemplate.delete(noteDetailRedisKey);
        }

        // 笔记正文与 contentUuid 处理：
        // 若将无正文笔记更新为有正文笔记，提前生成 UUID 并随元数据一起写回 t_note
        String content = updateNoteReqDTO.getContent();
        String originalContentUuid = selectNoteDO.getContentUuid();
        String targetContentUuid = StringUtils.isNotBlank(content)
                ? (StringUtils.isBlank(originalContentUuid) ? UUID.randomUUID().toString() : originalContentUuid)
                : originalContentUuid;

        // 更新笔记元数据表 t_note
        NoteDO noteDO = NoteDO.builder()
                .id(noteId)
                .title(updateNoteReqDTO.getTitle())
                .isContentEmpty(StringUtils.isBlank(content))
                .contentUuid(targetContentUuid)
                .topicId(topicId)
                .topicName(topicName)
                .type(type)
                .imgUris(imgUris)
                .videoUri(videoUri)
                .visible(targetVisible)
                .updateTime(LocalDateTime.now())
                .build();

        noteDOMapper.updateById(noteDO);

        // 一致性保证：延迟双删策略
        // 异步发送延时消息
        sendDelayDeleteRedisNoteCacheMQ(Arrays.asList(noteId, currUserId));


        // 删除本地缓存
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE,noteId);//表示同步发送 MQ
        log.info("====> MQ：删除笔记本地缓存发送成功...");

        // 笔记内容更新
        boolean isUpdateContentSuccess;
        if (StringUtils.isBlank(content)) {
            // 仅当原笔记存在 contentUuid 时才删除 K-V 存储，避免对无正文笔记传入 null UUID 引发异常
            isUpdateContentSuccess = StringUtils.isBlank(originalContentUuid)
                    || keyValueRpcService.deleteNoteContent(originalContentUuid);
        } else {
            // 调用 K-V 更新短文本
            isUpdateContentSuccess = keyValueRpcService.saveNoteContent(targetContentUuid, content);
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

    public Response<Void> visibleOnlyMe(UpdateNoteVisibleOnlyMeReqDTO updateNoteVisibleOnlyMeReqDTO) {
        return updateNoteVisible(updateNoteVisibleOnlyMeReqDTO.getId(), NoteVisibleEnum.PRIVATE);
    }

    public Response<Void> visiblePublic(UpdateNoteVisibleOnlyMeReqDTO updateNoteVisibleOnlyMeReqDTO) {
        return updateNoteVisible(updateNoteVisibleOnlyMeReqDTO.getId(), NoteVisibleEnum.PUBLIC);
    }

    private Response<Void> updateNoteVisible(Long noteId, NoteVisibleEnum targetVisible) {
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
                .visible(targetVisible.getCode())// 更新笔记可见范围
                .updateTime(LocalDateTime.now())
                .build();

        UpdateWrapper<NoteDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("id", noteId)
                .eq("status", NoteStatusEnum.NORMAL.getCode());

        // 执行更新 SQL
        int count = noteDOMapper.update(noteDO, updateWrapper);

        // 若影响的行数为 0，则表示该笔记无法修改可见范围
        if (count == 0) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_VISIBLE_ONLY_ME);
        }

        // 删除 Redis 缓存（笔记详情 + 个人主页公开笔记列表）
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        String publishedNoteListRedisKey = RedisKeyConstants.buildPublishedNoteListKey(currUserId);
        redisTemplate.delete(Arrays.asList(noteDetailRedisKey, publishedNoteListRedisKey));

        // 延迟双删，避免并发读回填旧的公开列表缓存
        sendDelayDeleteRedisNoteCacheMQ(Arrays.asList(noteId, currUserId));

        // 同步发送广播模式 MQ，将所有实例中的本地缓存都删除掉
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, noteId);
        log.info("====> MQ：删除笔记本地缓存发送成功...");

        return Response.success();
    }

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
}
