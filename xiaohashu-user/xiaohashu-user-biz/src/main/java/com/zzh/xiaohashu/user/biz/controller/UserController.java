package com.zzh.xiaohashu.user.biz.controller;

import com.zzh.framework.biz.operationlog.aspect.ApiOperationLog;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.biz.model.dto.FindUserProfileReqDTO;
import com.zzh.xiaohashu.user.biz.model.vo.FindUserProfileRspVO;
import com.zzh.xiaohashu.user.dto.req.*;
import com.zzh.xiaohashu.user.biz.model.dto.UpdateUserInfoReqDTO;
import com.zzh.xiaohashu.user.biz.service.UserService;
import com.zzh.xiaohashu.user.dto.resp.FindUserByIdRspVO;
import com.zzh.xiaohashu.user.dto.resp.FindUserByPhoneRspVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;


@RestController
@RequestMapping("/user")
@Slf4j
public class UserController {
    @Resource
    private UserService userService;

    /**
     * 用户信息修改
     *
     * @param updateUserInfoReqDTO
     * @return
     */
    @PostMapping(value = "/update", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Response<?> updateUserInfo(@Validated UpdateUserInfoReqDTO updateUserInfoReqDTO) {
        return userService.updateUserInfo(updateUserInfoReqDTO);
    }
// ===================================== 对其他服务提供的接口 =====================================
    /**
     * 用户注册
     *
     * @param registerUserReqDTO
     * @return
     */
    @PostMapping("/register")
    @ApiOperationLog(description = "用户注册")
    public Response<Long> register(@Validated @RequestBody RegisterUserReqDTO registerUserReqDTO) {
        return userService.register(registerUserReqDTO);
    }

    /**
     * 根据手机号查询用户信息
     *
     * @param findUserByPhoneReqDTO
     * @return
     */
    @PostMapping("/findByPhone")
    public Response<FindUserByPhoneRspVO> findByPhone(@Validated @RequestBody FindUserByPhoneReqDTO findUserByPhoneReqDTO) {
        return userService.findByPhone(findUserByPhoneReqDTO);
    }

    /**
     * 修改密码
     *
     * @param updateUserPasswordReqDTO
     * @return
     */
    @PostMapping("/password/update")
    public Response<Void> updatePassword(@Validated @RequestBody UpdateUserPasswordReqDTO updateUserPasswordReqDTO) {
        return userService.updatePassword(updateUserPasswordReqDTO);
    }

    @PostMapping("/findById")
    @ApiOperationLog(description = "查询用户信息")
    public Response<FindUserByIdRspVO> findById(@Validated @RequestBody FindUserByIdReqDTO findUserByIdReqDTO) {
        return userService.findById(findUserByIdReqDTO);
    }

    @PostMapping("/findByIds")
    @ApiOperationLog(description = "批量查询用户信息")
    public Response<List<FindUserByIdRspVO>> findByIds(@Validated @RequestBody FindUsersByIdsReqDTO findUsersByIdsReqDTO) {
        return userService.findByIds(findUsersByIdsReqDTO);
    }

    /**
     * 获取用户主页信息
     *
     * @return
     */
    @PostMapping(value = "/profile")
    public Response<FindUserProfileRspVO> findUserProfile(@Validated @RequestBody FindUserProfileReqDTO findUserProfileReqDTO) {
        return userService.findUserProfile(findUserProfileReqDTO);
    }
}
