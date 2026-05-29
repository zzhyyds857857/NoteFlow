package com.zzh.xiaohashu.kv.biz.service.impl;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.kv.biz.domain.dataobject.CommentContentDO;
import com.zzh.xiaohashu.kv.biz.domain.dataobject.CommentContentPrimaryKey;
import com.zzh.xiaohashu.kv.biz.service.CommentContentService;
import com.zzh.xiaohashu.kv.dto.req.BatchAddCommentContentReqDTO;
import com.zzh.xiaohashu.kv.dto.req.CommentContentReqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.cassandra.core.CassandraTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * @author zzh
 * @description: 评论内容存储业务
 * @date 2026/5/27 16:05
 */
@Service
@Slf4j
public class CommentContentServiceImpl implements CommentContentService {
    @Resource
    private CassandraTemplate cassandraTemplate;

    @Override
    public Response<?> batchAddCommentContent(BatchAddCommentContentReqDTO batchAddCommentContentReqDTO) {
        List<CommentContentReqDTO> comments = batchAddCommentContentReqDTO.getComments();

        // 前端传的参数对象CommentContentReqDTO 转成 Cassandra 对应的实体对象CommentContentDO
        List<CommentContentDO> contentDOS = comments.stream()
                .map(commentContentReqDTO -> {
                    // 构建主键类
                    CommentContentPrimaryKey commentContentPrimaryKey = CommentContentPrimaryKey.builder()
                            .noteId(commentContentReqDTO.getNoteId())
                            .yearMonth(commentContentReqDTO.getYearMonth())
                            .contentId(UUID.fromString(commentContentReqDTO.getContentId()))
                            .build();

                    // DO 实体类
                    CommentContentDO commentContentDO = CommentContentDO.builder()
                            .primaryKey(commentContentPrimaryKey)
                            .content(commentContentReqDTO.getContent())
                            .build();

                    return commentContentDO;
                }).toList();

        // 批量插入
        cassandraTemplate.batchOps()//开启批量操作
                .insert(contentDOS)
                .execute();//执行批量插入

        return Response.success();
    }
}
