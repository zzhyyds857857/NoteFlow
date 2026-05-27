package com.zzh.xiaohashu.comment.biz.service.impl;

import com.google.common.base.Preconditions;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.xiaohashu.comment.biz.constant.MQConstants;
import com.zzh.xiaohashu.comment.biz.model.dto.PublishCommentMqDTO;
import com.zzh.xiaohashu.comment.biz.model.dto.PublishCommentReqDTO;
import com.zzh.xiaohashu.comment.biz.retry.SendMqRetryHelper;
import com.zzh.xiaohashu.comment.biz.service.CommentService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@Slf4j
public class CommentServiceImpl implements CommentService {
    @Resource
    private RocketMQTemplate rocketMQTemplate;
    @Resource
    private SendMqRetryHelper sendMqRetryHelper;

    /**
     * 发布评论
     *
     * @param publishCommentReqDTO
     * @return
     */
    @Override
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

        // 发送 MQ
        // 构建消息体 DTO
        PublishCommentMqDTO publishCommentMqDTO = PublishCommentMqDTO.builder()
                .noteId(publishCommentReqDTO.getNoteId())
                .content(content)
                .imageUrl(imageUrl)
                .replyCommentId(publishCommentReqDTO.getReplyCommentId())
                .createTime(LocalDateTime.now())
                .creatorId(creatorId)
                .build();

        // 异步发送 MQ (包含重试机制)
        sendMqRetryHelper.asyncSend(MQConstants.TOPIC_PUBLISH_COMMENT, JsonUtils.toJsonString(publishCommentMqDTO));

        return Response.success();
    }
}
