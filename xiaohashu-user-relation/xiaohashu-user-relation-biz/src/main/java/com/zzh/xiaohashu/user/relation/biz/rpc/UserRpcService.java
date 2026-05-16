package com.zzh.xiaohashu.user.relation.biz.rpc;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.api.UserFeignApi;
import com.zzh.xiaohashu.user.dto.req.FindUserByIdReqDTO;
import com.zzh.xiaohashu.user.dto.resp.FindUserByIdRspVO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class UserRpcService {
    @Resource
    private UserFeignApi userFeignApi;

    public FindUserByIdRspVO findById(Long userId){

        FindUserByIdReqDTO findUserByIdReqDTO = new FindUserByIdReqDTO();
        findUserByIdReqDTO.setId(userId);

        Response<FindUserByIdRspVO> response = userFeignApi.findById(findUserByIdReqDTO);

        if(Objects.isNull(response) || !response.isSuccess()){
            return null;
        }
        return response.getData();
    }
}
