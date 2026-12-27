package com.zzh.noteflow.count.biz.fallback;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.count.dto.FindNoteCountsByIdsReqDTO;
import com.zzh.noteflow.count.dto.FindUserCountsByIdReqDTO;
import com.zzh.noteflow.count.dto.FindUserCountsByIdsReqDTO;
import com.zzh.noteflow.count.fallback.CountFeignApiFallback;
import com.zzh.noteflow.count.vo.FindNoteCountsByIdRspVO;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CountFeignApiFallbackTest {

    private final CountFeignApiFallback fallback = new CountFeignApiFallback();

    @Test
    void findUserCount_shouldReturnZeroDefaultsAndHandleNullRequest() {
        FindUserCountsByIdReqDTO req = FindUserCountsByIdReqDTO.builder().userId(1001L).build();
        Response<FindUserCountsByIdRspVO> rsp = fallback.findUserCount(req);

        assertTrue(rsp.isSuccess());
        assertNotNull(rsp.getData());
        assertEquals(1001L, rsp.getData().getUserId());
        assertEquals(0L, rsp.getData().getNoteTotal());
        assertEquals(0L, rsp.getData().getFansTotal());
        assertEquals(0L, rsp.getData().getFollowingTotal());
        assertEquals(0L, rsp.getData().getLikeTotal());
        assertEquals(0L, rsp.getData().getCollectTotal());

        Response<FindUserCountsByIdRspVO> nullRsp = fallback.findUserCount(null);
        assertTrue(nullRsp.isSuccess());
        assertNull(nullRsp.getData().getUserId());
    }

    @Test
    void findUsersCount_shouldReturnZeroDefaultsForEachUserAndHandleNull() {
        FindUserCountsByIdsReqDTO req = FindUserCountsByIdsReqDTO.builder().userIds(List.of(1L, 2L)).build();
        Response<List<FindUserCountsByIdRspVO>> rsp = fallback.findUsersCount(req);

        assertTrue(rsp.isSuccess());
        assertEquals(2, rsp.getData().size());
        assertEquals(1L, rsp.getData().get(0).getUserId());
        assertEquals(0L, rsp.getData().get(0).getFansTotal());
        assertEquals(2L, rsp.getData().get(1).getUserId());

        Response<List<FindUserCountsByIdRspVO>> nullRsp = fallback.findUsersCount(null);
        assertTrue(nullRsp.isSuccess());
        assertTrue(nullRsp.getData().isEmpty());
    }

    @Test
    void findNotesCount_shouldReturnZeroDefaultsForEachNoteAndHandleNull() {
        FindNoteCountsByIdsReqDTO req = FindNoteCountsByIdsReqDTO.builder().noteIds(List.of(10L, 20L)).build();
        Response<List<FindNoteCountsByIdRspVO>> rsp = fallback.findNotesCount(req);

        assertTrue(rsp.isSuccess());
        assertEquals(2, rsp.getData().size());
        assertEquals(10L, rsp.getData().get(0).getNoteId());
        assertEquals(0L, rsp.getData().get(0).getLikeTotal());
        assertEquals(0L, rsp.getData().get(0).getCollectTotal());
        assertEquals(0L, rsp.getData().get(0).getCommentTotal());
        assertEquals(20L, rsp.getData().get(1).getNoteId());

        Response<List<FindNoteCountsByIdRspVO>> nullIdsRsp = fallback.findNotesCount(new FindNoteCountsByIdsReqDTO());
        assertTrue(nullIdsRsp.isSuccess());
        assertTrue(nullIdsRsp.getData().isEmpty());

        Response<List<FindNoteCountsByIdRspVO>> nullRsp = fallback.findNotesCount(null);
        assertTrue(nullRsp.isSuccess());
        assertTrue(nullRsp.getData().isEmpty());
    }
}
