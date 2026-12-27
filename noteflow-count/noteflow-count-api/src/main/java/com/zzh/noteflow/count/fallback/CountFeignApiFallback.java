package com.zzh.noteflow.count.fallback;

import com.google.common.collect.Lists;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.count.api.CountFeignApi;
import com.zzh.noteflow.count.dto.FindNoteCountsByIdsReqDTO;
import com.zzh.noteflow.count.dto.FindUserCountsByIdReqDTO;
import com.zzh.noteflow.count.dto.FindUserCountsByIdsReqDTO;
import com.zzh.noteflow.count.vo.FindNoteCountsByIdRspVO;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j
public class CountFeignApiFallback implements CountFeignApi {

    /**
     * 查询用户计数降级
     *
     * @param findUserCountsByIdReqDTO
     * @return
     */
    @Override
    public Response<FindUserCountsByIdRspVO> findUserCount(FindUserCountsByIdReqDTO findUserCountsByIdReqDTO) {
        // 要查询的用户 ID
        Long userId = findUserCountsByIdReqDTO != null ? findUserCountsByIdReqDTO.getUserId() : null;
        log.warn("==> [CountFeignApiFallback] 查询用户计数降级返回 0, userId: {}", userId);

        // 降级后，所有计数默认为 0
        return Response.success(FindUserCountsByIdRspVO.builder()
                .userId(userId)
                .noteTotal(0L)
                .likeTotal(0L)
                .followingTotal(0L)
                .fansTotal(0L)
                .collectTotal(0L)
                .build());
    }

    /**
     * 批量查询用户计数降级
     *
     * @param findUserCountsByIdsReqDTO
     * @return
     */
    @Override
    public Response<List<FindUserCountsByIdRspVO>> findUsersCount(FindUserCountsByIdsReqDTO findUserCountsByIdsReqDTO) {
        List<FindUserCountsByIdRspVO> rspList = Lists.newArrayList();
        List<Long> userIds = findUserCountsByIdsReqDTO != null ? findUserCountsByIdsReqDTO.getUserIds() : null;
        log.warn("==> [CountFeignApiFallback] 批量查询用户计数降级返回 0, userIds: {}", userIds);
        if (userIds != null) {
            userIds.forEach(userId -> rspList.add(FindUserCountsByIdRspVO.builder()
                    .userId(userId)
                    .noteTotal(0L)
                    .likeTotal(0L)
                    .followingTotal(0L)
                    .fansTotal(0L)
                    .collectTotal(0L)
                    .build()));
        }
        return Response.success(rspList);
    }

    /**
     * 批量查询笔记计数降级
     *
     * @param findNoteCountsByIdsReqDTO
     * @return
     */
    @Override
    public Response<List<FindNoteCountsByIdRspVO>> findNotesCount(FindNoteCountsByIdsReqDTO findNoteCountsByIdsReqDTO) {
        List<FindNoteCountsByIdRspVO> findNoteCountsByIdRspDTOS = Lists.newArrayList();

        List<Long> noteIds = findNoteCountsByIdsReqDTO != null ? findNoteCountsByIdsReqDTO.getNoteIds() : null;
        log.warn("==> [CountFeignApiFallback] 批量查询笔记计数降级返回 0, noteIds: {}", noteIds);
        if (noteIds != null) {
            noteIds.forEach(noteId ->
                    findNoteCountsByIdRspDTOS.add(FindNoteCountsByIdRspVO.builder()
                            .noteId(noteId)
                            .collectTotal(0L)
                            .commentTotal(0L)
                            .likeTotal(0L)
                            .build())
            );
        }

        return Response.success(findNoteCountsByIdRspDTOS);
    }

}
