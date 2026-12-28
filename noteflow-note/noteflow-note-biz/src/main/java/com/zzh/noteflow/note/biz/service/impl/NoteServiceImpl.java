package com.zzh.noteflow.note.biz.service.impl;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.note.biz.model.dto.*;
import com.zzh.noteflow.note.biz.model.vo.FindNoteDetailRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindNoteIsLikedAndCollectedRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindPublishedNoteListRspVO;
import com.zzh.noteflow.note.biz.service.NoteService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

/**
 * 笔记服务门面实现：对外保持 NoteService 契约不变，按命令/查询/互动委托给对应领域服务。
 */
@Service
public class NoteServiceImpl implements NoteService {

    @Resource
    private NoteCommandService noteCommandService;
    @Resource
    private NoteQueryService noteQueryService;
    @Resource
    private NoteInteractionService noteInteractionService;

    @Override
    public Response<Void> publishNote(PublishNoteReqDTO publishNoteReqDTO) {
        return noteCommandService.publishNote(publishNoteReqDTO);
    }

    @Override
    public Response<FindNoteDetailRspVO> findNoteDetail(FindNoteDetailReqDTO findNoteDetailReqDTO) {
        return noteQueryService.findNoteDetail(findNoteDetailReqDTO);
    }

    @Override
    public Response<Void> updateNote(UpdateNoteReqDTO updateNoteReqDTO) {
        return noteCommandService.updateNote(updateNoteReqDTO);
    }

    @Override
    public void deleteNoteLocalCache(Long noteId) {
        noteQueryService.deleteNoteLocalCache(noteId);
    }

    @Override
    public Response<Void> deleteNote(DeleteNoteReqDTO deleteNoteReqDTO) {
        return noteCommandService.deleteNote(deleteNoteReqDTO);
    }

    @Override
    public Response<Void> visibleOnlyMe(UpdateNoteVisibleOnlyMeReqDTO updateNoteVisibleOnlyMeReqDTO) {
        return noteCommandService.visibleOnlyMe(updateNoteVisibleOnlyMeReqDTO);
    }

    @Override
    public Response<Void> visiblePublic(UpdateNoteVisibleOnlyMeReqDTO updateNoteVisibleOnlyMeReqDTO) {
        return noteCommandService.visiblePublic(updateNoteVisibleOnlyMeReqDTO);
    }

    @Override
    public Response<Void> topNote(TopNoteReqDTO topNoteReqDTO) {
        return noteCommandService.topNote(topNoteReqDTO);
    }

    @Override
    public Response<Void> likeNote(LikeNoteReqDTO likeNoteReqDTO) {
        return noteInteractionService.likeNote(likeNoteReqDTO);
    }

    @Override
    public Response<Void> unlikeNote(UnlikeNoteReqDTO unlikeNoteReqDTO) {
        return noteInteractionService.unlikeNote(unlikeNoteReqDTO);
    }

    @Override
    public Response<Void> collectNote(CollectNoteReqDTO collectNoteReqDTO) {
        return noteInteractionService.collectNote(collectNoteReqDTO);
    }

    @Override
    public Response<Void> unCollectNote(UnCollectNoteReqDTO unCollectNoteReqDTO) {
        return noteInteractionService.unCollectNote(unCollectNoteReqDTO);
    }

    @Override
    public Response<FindNoteIsLikedAndCollectedRspVO> isLikedAndCollectedData(FindNoteIsLikedAndCollectedReqDTO findNoteIsLikedAndCollectedReqDTO) {
        return noteQueryService.isLikedAndCollectedData(findNoteIsLikedAndCollectedReqDTO);
    }

    @Override
    public Response<FindPublishedNoteListRspVO> findPublishedNoteList(FindPublishedNoteListReqDTO findPublishedNoteListReqDTO) {
        return noteQueryService.findPublishedNoteList(findPublishedNoteListReqDTO);
    }

    @Override
    public Response<FindPublishedNoteListRspVO> findCollectedNoteList(FindPublishedNoteListReqDTO findPublishedNoteListReqDTO) {
        return noteQueryService.findCollectedNoteList(findPublishedNoteListReqDTO);
    }

    @Override
    public Response<FindPublishedNoteListRspVO> findLikedNoteList(FindPublishedNoteListReqDTO findPublishedNoteListReqDTO) {
        return noteQueryService.findLikedNoteList(findPublishedNoteListReqDTO);
    }
}
