package com.zzh.xiaohashu.auth.rpc;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.api.UserFeignApi;
import com.zzh.xiaohashu.user.dto.req.FindUserByPhoneReqDTO;
import com.zzh.xiaohashu.user.dto.req.RegisterUserReqDTO;
import com.zzh.xiaohashu.user.dto.req.UpdateUserPasswordReqDTO;
import com.zzh.xiaohashu.user.dto.resp.FindUserByPhoneRspVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class UserRpcService {
    @Resource
    private UserFeignApi userFeignApi;

    /**
     * 注册用户
     *
     * @param phone 手机号
     * @return 用户ID
     */
    public Long registerUser(String phone) {
        RegisterUserReqDTO registerUserReqDTO = new RegisterUserReqDTO();
        registerUserReqDTO.setPhone(phone);
        Response<Long> response = userFeignApi.registerUser(registerUserReqDTO);

        if (!response.isSuccess()) {
            log.error("==> 注册用户失败, phone: {}, errorCode: {}, Message: {}",
                    phone, response.getErrorCode(), response.getMessage());
            return null;
        }

        return response.getData();
    }
    /**
     * 根据手机号查询用户信息
     *
     * @param phone 手机号
     * @return 用户信息
     */
    public FindUserByPhoneRspVO findUserByPhone(String phone){
        FindUserByPhoneReqDTO findUserByPhoneReqDTO = new FindUserByPhoneReqDTO();
        findUserByPhoneReqDTO.setPhone(phone);

        Response<FindUserByPhoneRspVO> response = userFeignApi.findByPhone(findUserByPhoneReqDTO);

        if (!response.isSuccess()) {
            return null;
        }

        return response.getData();
    }

    /**
     * 修改密码
     *
     * @param encodePassword 加密后的密码
     */
    public void updatePassword(String encodePassword) {
        UpdateUserPasswordReqDTO updateUserPasswordReqDTO = new UpdateUserPasswordReqDTO();
        updateUserPasswordReqDTO.setEncodePassword(encodePassword);

        userFeignApi.updatePassword(updateUserPasswordReqDTO);
    }
}
