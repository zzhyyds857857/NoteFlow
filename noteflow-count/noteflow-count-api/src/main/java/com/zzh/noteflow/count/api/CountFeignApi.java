package com.zzh.noteflow.count.api;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.count.constant.ApiConstants;
import com.zzh.noteflow.count.dto.FindNoteCountsByIdsReqDTO;
import com.zzh.noteflow.count.dto.FindUserCountsByIdReqDTO;
import com.zzh.noteflow.count.dto.FindUserCountsByIdsReqDTO;
import com.zzh.noteflow.count.fallback.CountFeignApiFallback;
import com.zzh.noteflow.count.vo.FindNoteCountsByIdRspVO;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * @author zzh
 * @description Count Feign Api
 * @date 2021/1/27
 */
@FeignClient(name = ApiConstants.SERVICE_NAME, fallback = CountFeignApiFallback.class)//指定降级处理类
public interface CountFeignApi {

    String PREFIX = "/count";

    /**
     * 查询用户计数
     *
     * @param findUserCountsByIdReqDTO
     * @return
     */
    @PostMapping(value = PREFIX + "/user/data")
    Response<FindUserCountsByIdRspVO> findUserCount(@RequestBody FindUserCountsByIdReqDTO findUserCountsByIdReqDTO);

    /**
     * 批量查询用户计数
     *
     * @param findUserCountsByIdsReqDTO
     * @return
     */
    @PostMapping(value = PREFIX + "/users/data")
    Response<List<FindUserCountsByIdRspVO>> findUsersCount(@RequestBody FindUserCountsByIdsReqDTO findUserCountsByIdsReqDTO);

    /**
     * 批量查询笔记计数
     *
     * @param findNoteCountsByIdsReqDTO
     * @return
     */
    @PostMapping(value = PREFIX + "/notes/data")
    Response<List<FindNoteCountsByIdRspVO>> findNotesCount(@RequestBody FindNoteCountsByIdsReqDTO findNoteCountsByIdsReqDTO);

}
