package com.zzh.noteflow.note.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.note.biz.model.dto.*;
import com.zzh.noteflow.note.biz.model.vo.FindNoteDetailRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindNoteIsLikedAndCollectedRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindPublishedNoteListRspVO;

import java.util.concurrent.ExecutionException;

public interface NoteService {
    /**
     * 笔记发布
     *
     * @param publishNoteReqDTO
     * @return
     */
    Response<Void> publishNote(PublishNoteReqDTO publishNoteReqDTO);

    /**
     * 笔记详情
     * @param findNoteDetailReqDTO
     * @return
     */
    Response<FindNoteDetailRspVO> findNoteDetail(FindNoteDetailReqDTO findNoteDetailReqDTO) throws ExecutionException, InterruptedException;

    /**
     * 笔记更新
     * @param updateNoteReqDTO
     * @return
     */
    Response<Void> updateNote(UpdateNoteReqDTO updateNoteReqDTO);

    /**
     * 删除本地笔记缓存
     * @param noteId
     */
    void deleteNoteLocalCache(Long noteId);

    /**
     * 删除笔记
     * @param deleteNoteReqDTO
     * @return
     */
    Response<Void> deleteNote(DeleteNoteReqDTO deleteNoteReqDTO);

    /**
     * 笔记仅对自己可见
     * @param updateNoteVisibleOnlyMeReqDTO
     * @return
     */
    Response<Void> visibleOnlyMe(UpdateNoteVisibleOnlyMeReqDTO updateNoteVisibleOnlyMeReqDTO);

    /**
     * 取消仅自己可见（恢复为公开可见）
     * @param updateNoteVisibleOnlyMeReqDTO
     * @return
     */
    Response<Void> visiblePublic(UpdateNoteVisibleOnlyMeReqDTO updateNoteVisibleOnlyMeReqDTO);

    /**
     * 笔记置顶 / 取消置顶
     * @param topNoteReqDTO
     * @return
     */
    Response<Void> topNote(TopNoteReqDTO topNoteReqDTO);

    /**
     * 点赞笔记
     * @param likeNoteReqDTO
     * @return
     */
    Response<Void> likeNote(LikeNoteReqDTO likeNoteReqDTO);

    /**
     * 取消点赞笔记
     * @param unlikeNoteReqDTO
     * @return
     */
    Response<Void> unlikeNote(UnlikeNoteReqDTO unlikeNoteReqDTO);

    /**
     * 收藏笔记
     * @param collectNoteReqDTO
     * @return
     */
    Response<Void> collectNote(CollectNoteReqDTO collectNoteReqDTO);

    /**
     * 取消收藏笔记
     * @param unCollectNoteReqDTO
     * @return
     */
    Response<Void> unCollectNote(UnCollectNoteReqDTO unCollectNoteReqDTO);

    /**
     * 获取是否点赞、收藏数据
     * @param findNoteIsLikedAndCollectedReqDTO
     * @return
     */
    Response<FindNoteIsLikedAndCollectedRspVO> isLikedAndCollectedData(FindNoteIsLikedAndCollectedReqDTO findNoteIsLikedAndCollectedReqDTO);

    /**
     * 用户主页 - 查询已发布的笔记列表
     * @param findPublishedNoteListReqDTO
     * @return
     */
    Response<FindPublishedNoteListRspVO> findPublishedNoteList(FindPublishedNoteListReqDTO findPublishedNoteListReqDTO);

    /**
     * 用户主页 - 查询收藏的笔记列表
     */
    Response<FindPublishedNoteListRspVO> findCollectedNoteList(FindPublishedNoteListReqDTO findPublishedNoteListReqDTO);

    /**
     * 用户主页 - 查询赞过的笔记列表
     */
    Response<FindPublishedNoteListRspVO> findLikedNoteList(FindPublishedNoteListReqDTO findPublishedNoteListReqDTO);
}
