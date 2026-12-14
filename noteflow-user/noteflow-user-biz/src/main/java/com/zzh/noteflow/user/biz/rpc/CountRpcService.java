package com.zzh.noteflow.user.biz.rpc;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.count.api.CountFeignApi;
import com.zzh.noteflow.count.dto.FindUserCountsByIdReqDTO;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * @author zzh
 * @description 计数服务
 * @date 2022/1/26 10:03
 */
@Component
public class CountRpcService {
    @Resource
    private CountFeignApi countFeignApi;

    /**
     * 查询用户计数信息
     * @param userId
     * @return
     */
    public FindUserCountsByIdRspVO findUserCountById(Long userId) {
        FindUserCountsByIdReqDTO findUserCountsByIdReqDTO = new FindUserCountsByIdReqDTO();
        findUserCountsByIdReqDTO.setUserId(userId);

        Response<FindUserCountsByIdRspVO> response = countFeignApi.findUserCount(findUserCountsByIdReqDTO);

        if(Objects.isNull(response)|| !response.isSuccess()){
            return null;
        }

        return response.getData();
    }
}
