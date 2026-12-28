package com.zzh.noteflow.note.biz.controller;

import com.zzh.framework.biz.operationlog.aspect.ApiOperationLog;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.note.biz.model.dto.*;
import com.zzh.noteflow.note.biz.model.vo.FindNoteDetailRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindNoteIsLikedAndCollectedRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindPublishedNoteListRspVO;
import com.zzh.noteflow.note.biz.service.NoteService;
import jakarta.annotation.Resource;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/note")
@Slf4j
public class NoteController {
    @Resource
    private NoteService noteService;

    @PostMapping(value = "/publish")
    @ApiOperationLog(description = "笔记发布")
    public Response<Void> publishNote(@Validated @RequestBody PublishNoteReqDTO publishNoteReqDTO) {
        return noteService.publishNote(publishNoteReqDTO);
    }

    @SneakyThrows
    @PostMapping(value = "/detail")
    @ApiOperationLog(description = "笔记详情")
    public Response<FindNoteDetailRspVO> findNoteDetail(@Validated @RequestBody FindNoteDetailReqDTO findNoteDetailReqDTO) {
        return noteService.findNoteDetail(findNoteDetailReqDTO);
    }
    @PostMapping(value = "/update")
    @ApiOperationLog(description = "笔记修改")
    public Response<Void> updateNote(@Validated @RequestBody UpdateNoteReqDTO updateNoteReqDTO) {
        return noteService.updateNote(updateNoteReqDTO);
    }

    @PostMapping(value = "/delete")
    @ApiOperationLog(description = "删除笔记")
    public Response<Void> deleteNote(@Validated @RequestBody DeleteNoteReqDTO deleteNoteReqDTO) {
        return noteService.deleteNote(deleteNoteReqDTO);
    }

    @PostMapping(value = "/visible/onlyme")
    @ApiOperationLog(description = "笔记仅对自己可见")
    public Response<Void> visibleOnlyMe(@Validated @RequestBody UpdateNoteVisibleOnlyMeReqDTO updateNoteVisibleOnlyMeReqDTO) {
        return noteService.visibleOnlyMe(updateNoteVisibleOnlyMeReqDTO);
    }

    @PostMapping(value = "/visible/public")
    @ApiOperationLog(description = "笔记取消仅自己可见（设为公开）")
    public Response<Void> visiblePublic(@Validated @RequestBody UpdateNoteVisibleOnlyMeReqDTO updateNoteVisibleOnlyMeReqDTO) {
        return noteService.visiblePublic(updateNoteVisibleOnlyMeReqDTO);
    }

    @PostMapping(value = "/top")
    @ApiOperationLog(description = "置顶/取消置顶笔记")
    public Response<?> topNote(@Validated @RequestBody TopNoteReqDTO topNoteReqDTO) {
        return noteService.topNote(topNoteReqDTO);
    }

    @PostMapping(value = "/like")
    @ApiOperationLog(description = "点赞笔记")
    public Response<Void> likeNote(@Validated @RequestBody LikeNoteReqDTO likeNoteReqDTO) {
        return noteService.likeNote(likeNoteReqDTO);
    }

    @PostMapping(value = "/unlike")
    @ApiOperationLog(description = "取消点赞笔记")
    public Response<Void> unlikeNote(@Validated @RequestBody UnlikeNoteReqDTO unlikeNoteReqDTO) {
        return noteService.unlikeNote(unlikeNoteReqDTO);
    }

    @PostMapping(value = "/collect")
    @ApiOperationLog(description = "收藏笔记")
    public Response<Void> collectNote(@Validated @RequestBody CollectNoteReqDTO collectNoteReqDTO) {
        return noteService.collectNote(collectNoteReqDTO);
    }

    @PostMapping(value = "/uncollect")
    @ApiOperationLog(description = "取消收藏笔记")
    public Response<?> unCollectNote(@Validated @RequestBody UnCollectNoteReqDTO unCollectNoteReqDTO) {
        return noteService.unCollectNote(unCollectNoteReqDTO);
    }

    @PostMapping(value = "/isLikedAndCollectedData")
    @ApiOperationLog(description = "获取当前用户是否点赞、收藏数据")
    public Response<FindNoteIsLikedAndCollectedRspVO> isLikedAndCollectedData(@Validated @RequestBody FindNoteIsLikedAndCollectedReqDTO findNoteIsLikedAndCollectedReqDTO) {
        return noteService.isLikedAndCollectedData(findNoteIsLikedAndCollectedReqDTO);
    }

    @PostMapping(value = "/published/list")
    @ApiOperationLog(description = "用户主页 - 已发布笔记列表")
    public Response<FindPublishedNoteListRspVO> findPublishedNoteList(@Validated @RequestBody FindPublishedNoteListReqDTO findPublishedNoteListReqDTO) {
        return noteService.findPublishedNoteList(findPublishedNoteListReqDTO);
    }

    @PostMapping(value = "/collected/list")
    @ApiOperationLog(description = "用户主页 - 收藏的笔记列表")
    public Response<FindPublishedNoteListRspVO> findCollectedNoteList(@Validated @RequestBody FindPublishedNoteListReqDTO findPublishedNoteListReqDTO) {
        return noteService.findCollectedNoteList(findPublishedNoteListReqDTO);
    }

    @PostMapping(value = "/liked/list")
    @ApiOperationLog(description = "用户主页 - 赞过的笔记列表")
    public Response<FindPublishedNoteListRspVO> findLikedNoteList(@Validated @RequestBody FindPublishedNoteListReqDTO findPublishedNoteListReqDTO) {
        return noteService.findLikedNoteList(findPublishedNoteListReqDTO);
    }
}
