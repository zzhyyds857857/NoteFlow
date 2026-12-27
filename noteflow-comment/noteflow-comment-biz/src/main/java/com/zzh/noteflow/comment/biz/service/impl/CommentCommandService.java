package com.zzh.noteflow.comment.biz.service.impl;

import com.google.common.base.Preconditions;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.comment.biz.cache.CommentCacheManager;
import com.zzh.noteflow.comment.biz.constant.MQConstants;
import com.zzh.noteflow.comment.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.comment.biz.domain.dataobject.CommentDO;
import com.zzh.noteflow.comment.biz.domain.mapper.CommentDOMapper;
import com.zzh.noteflow.comment.biz.enums.CommentLevelEnum;
import com.zzh.noteflow.comment.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.comment.biz.model.dto.DeleteCommentReqDTO;
import com.zzh.noteflow.comment.biz.model.dto.PublishCommentReqDTO;
import com.zzh.noteflow.comment.biz.model.dto.PublishCommentMqDTO;
import com.zzh.noteflow.comment.biz.retry.SendMqRetryHelper;
import com.zzh.noteflow.comment.biz.rpc.DistributedIdGeneratorRpcService;
import com.zzh.noteflow.comment.biz.rpc.KeyValueRpcService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 评论命令领域服务：负责评论发布、评论删除与本地缓存失效
 */
@Service
@Slf4j
public class CommentCommandService {

    @Resource
    private SendMqRetryHelper sendMqRetryHelper;
    @Resource
    private DistributedIdGeneratorRpcService distributedIdGeneratorRpcService;
    @Resource
    private CommentDOMapper commentDOMapper;
    @Resource
    private KeyValueRpcService keyValueRpcService;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private RocketMQTemplate rocketMQTemplate;
    @Resource
    private TransactionTemplate transactionTemplate;
    @Resource
    private CommentCacheManager commentCacheManager;

    /**
     * 发布评论
     *
     * @param publishCommentReqDTO
     * @return
     */
    public Response<Void> publishComment(PublishCommentReqDTO publishCommentReqDTO) {
        // 评论正文
        String content = publishCommentReqDTO.getContent();
        // 附近图片
        String imageUrl = publishCommentReqDTO.getImageUrl();

        // 评论内容和图片不能同时为空
        Preconditions.checkArgument(StringUtils.isNotBlank(content) || StringUtils.isNotBlank(imageUrl),
                "评论正文和图片不能同时为空");

        // 发布者 ID
        Long creatorId = LoginUserContextHolder.getUserId();

        // RPC: 调用分布式 ID 生成服务，生成评论 ID
        String commentId = distributedIdGeneratorRpcService.generateCommentId();

        // 发送 MQ
        // 构建消息体 DTO
        PublishCommentMqDTO publishCommentMqDTO = PublishCommentMqDTO.builder()
                .noteId(publishCommentReqDTO.getNoteId())
                .content(content)
                .imageUrl(imageUrl)
                .replyCommentId(publishCommentReqDTO.getReplyCommentId())
                .createTime(LocalDateTime.now())
                .creatorId(creatorId)
                .commentId(Long.valueOf(commentId))
                .build();

        // 异步发送 MQ (包含重试机制)
        sendMqRetryHelper.asyncSend(MQConstants.TOPIC_PUBLISH_COMMENT, JsonUtils.toJsonString(publishCommentMqDTO));

        return Response.success();
    }

    /**
     * 删除评论
     *
     * @param deleteCommentReqDTO
     * @return
     */
    public Response<Void> deleteComment(DeleteCommentReqDTO deleteCommentReqDTO) {
        // 被删除的评论 ID
        Long commentId = deleteCommentReqDTO.getCommentId();

        // 1. 校验评论是否存在
        CommentDO commentDO = commentDOMapper.selectByPrimaryKey(commentId);

        if (Objects.isNull(commentDO)) {
            throw new BizException(ResponseCodeEnum.COMMENT_NOT_FOUND);
        }

        // 2. 校验是否有权限删除
        Long currUserId = LoginUserContextHolder.getUserId();
        if (!Objects.equals(currUserId, commentDO.getUserId())) {
            throw new BizException(ResponseCodeEnum.COMMENT_CANT_OPERATE);
        }

        // 3. 物理删除评论、评论内容
        transactionTemplate.execute( status -> {
            try {
                // 删除评论元数据
                commentDOMapper.deleteByPrimaryKey(commentId);

                // 删除评论内容
                keyValueRpcService.deleteCommentContent(commentDO.getNoteId(),
                        commentDO.getCreateTime(),
                        commentDO.getContentUuid());

                return null;
            } catch (Exception ex) {
                status.setRollbackOnly(); // 标记事务为回滚
                log.error("", ex);
                throw ex;
            }
        });

        // 4. 删除 Redis 缓存（ZSet 和 String）
        Integer level = commentDO.getLevel();
        Long noteId = commentDO.getNoteId();
        Long parentCommentId = commentDO.getParentId();

        // 根据评论级别，构建对应的 ZSet Key
        String redisZSetKey = Objects.equals(level, 1) ?
                RedisKeyConstants.buildCommentListKey(noteId) : RedisKeyConstants.buildChildCommentListKey(parentCommentId);

        // 使用 RedisTemplate 执行管道操作
        redisTemplate.executePipelined(new SessionCallback<>() {
            @Override
            public Object execute(RedisOperations operations) {
                // 删除 ZSet 中对应评论 ID
                operations.opsForZSet().remove(redisZSetKey, commentId);

                // 删除评论详情
                operations.delete(RedisKeyConstants.buildCommentDetailKey(commentId));
                return null;
            }
        });

        // 5. 发布广播 MQ, 将本地缓存删除
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_DELETE_COMMENT_LOCAL_CACHE, commentId, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【删除评论详情本地缓存】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【删除评论详情本地缓存】MQ 发送异常: ", throwable);
            }
        });

        // 6. 发送 MQ, 异步去更新计数、删除关联评论、热度值等
        // 构建消息对象，并将 DO 转成 Json 字符串设置到消息体中
        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(commentDO))
                .build();

        // 异步发送 MQ 消息，提升接口响应速度
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_DELETE_COMMENT, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【评论删除】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【评论删除】MQ 发送异常: ", throwable);
            }
        });

        return Response.success();
    }

    /**
     * 删除本地评论缓存
     *
     * @param commentId
     */
    public void deleteCommentLocalCache(Long commentId) {
        commentCacheManager.invalidate(commentId);
    }
}
