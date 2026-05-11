package com.zzh.xiaohashu.kv.biz.service.impl;

import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.kv.biz.domain.dataobject.NoteContentDO;
import com.zzh.xiaohashu.kv.biz.domain.repository.NoteContentRepository;
import com.zzh.xiaohashu.kv.biz.enums.ResponseCodeEnum;
import com.zzh.xiaohashu.kv.biz.service.NoteContentService;
import com.zzh.xiaohashu.kv.dto.req.AddNoteContentReqDTO;
import com.zzh.xiaohashu.kv.dto.req.DeleteNoteContentReqDTO;
import com.zzh.xiaohashu.kv.dto.req.FindNoteContentReqDTO;
import com.zzh.xiaohashu.kv.dto.rsp.FindNoteContentRspVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
public class NoteContentServiceImpl implements NoteContentService {
    @Resource
    private NoteContentRepository noteContentRepository;
    @Override
    public Response<Void> addNoteContent(AddNoteContentReqDTO addNoteContentReqDTO) {
        // 笔记 ID
        Long noteId = addNoteContentReqDTO.getNoteId();
        // 笔记内容
        String content = addNoteContentReqDTO.getContent();

        // 构建数据库 DO 实体类
        NoteContentDO nodeContent = NoteContentDO.builder()
                .id(UUID.randomUUID()) // TODO: 暂时用 UUID, 目的是为了下一章讲解压测，不用动态传笔记 ID。后续改为笔记服务传过来的笔记 ID
                .content(content)
                .build();

        // 插入数据
        noteContentRepository.save(nodeContent);

        return Response.success();
    }

    /**
     * 查询笔记内容
     *
     * @param findNoteContentReqDTO 笔记内容查询参数
     * @return 笔记内容
     */
    @Override
    public Response<FindNoteContentRspVO> findNoteContent(FindNoteContentReqDTO findNoteContentReqDTO) {
        // 笔记 ID
        String noteId = findNoteContentReqDTO.getNoteId();
        // 根据笔记 ID 查询笔记内容
        //返回的是 Optional<NoteContentDO> 容器类，包装可能为 null 的值
        Optional<NoteContentDO> optional = noteContentRepository.findById(UUID.fromString(noteId));

        // 若笔记内容不存在
        if(!optional.isPresent()){//如果 optional 里没有值
            throw new BizException(ResponseCodeEnum.NOTE_CONTENT_NOT_FOUND);
        }
        NoteContentDO noteContentDO = optional.get();
        // 构建返参 DTO
        FindNoteContentRspVO findNoteContentRspVO = FindNoteContentRspVO.builder()
                .noteId(noteContentDO.getId())
                .content(noteContentDO.getContent())
                .build();

        return Response.success(findNoteContentRspVO);
    }

    /**
     * 删除笔记内容
     *
     * @param deleteNoteContentReqDTO 删除笔记内容请求参数
     * @return 响应结果
     */
    @Override
    public Response<Void> deleteNoteContent(DeleteNoteContentReqDTO deleteNoteContentReqDTO) {
        // 笔记 ID
        String noteId = deleteNoteContentReqDTO.getNoteId();
        // 删除笔记内容
        noteContentRepository.deleteById(UUID.fromString(noteId));

        return Response.success();
    }
}
