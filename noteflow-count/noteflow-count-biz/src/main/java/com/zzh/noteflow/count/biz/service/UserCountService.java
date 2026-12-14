package com.zzh.noteflow.count.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import com.zzh.noteflow.count.dto.FindUserCountsByIdReqDTO;

/**
 * @author zzh
 * @description 用户计数服务
 * @date 2021/1/27
 */
public interface UserCountService {

    /**
     * 查询用户相关计数
     * @param findUserCountsByIdReqDTO
     * @return
     */
    Response<FindUserCountsByIdRspVO> findUserCountData(FindUserCountsByIdReqDTO findUserCountsByIdReqDTO);

}
