package com.zzh.xiaohashu.user.api;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.constant.ApiConstants;
import com.zzh.xiaohashu.user.dto.req.FindUserByIdReqDTO;
import com.zzh.xiaohashu.user.dto.req.FindUserByPhoneReqDTO;
import com.zzh.xiaohashu.user.dto.req.RegisterUserReqDTO;
import com.zzh.xiaohashu.user.dto.req.UpdateUserPasswordReqDTO;
import com.zzh.xiaohashu.user.dto.resp.FindUserByIdRspVO;
import com.zzh.xiaohashu.user.dto.resp.FindUserByPhoneRspVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = ApiConstants.SERVICE_NAME)
public interface UserFeignApi {

    String PREFIX = "/user";

    /**
     * 用户注册
     *
     * @param registerUserReqDTO
     * @return
     */
    @PostMapping(value = PREFIX + "/register")
    Response<Long> registerUser(@RequestBody RegisterUserReqDTO registerUserReqDTO);

    /**
     * 通过手机号查询用户
     *
     * @param findUserByPhoneReqDTO
     * @return
     */
    @PostMapping(value = PREFIX + "/findByPhone")
    Response<FindUserByPhoneRspVO> findByPhone(@RequestBody FindUserByPhoneReqDTO findUserByPhoneReqDTO);

    /**
     * 修改密码
     *
     * @param updateUserPasswordReqDTO
     * @return
     */
    @PostMapping(value = PREFIX + "/password/update")
    Response<Void> updatePassword(@RequestBody UpdateUserPasswordReqDTO updateUserPasswordReqDTO);

    /**
     * 根据用户 ID 查询用户信息
     *
     * @param findUserByIdReqDTO
     * @return
     */
    @PostMapping(value = PREFIX + "/findById")
    Response<FindUserByIdRspVO> findById(@RequestBody FindUserByIdReqDTO findUserByIdReqDTO);
}
