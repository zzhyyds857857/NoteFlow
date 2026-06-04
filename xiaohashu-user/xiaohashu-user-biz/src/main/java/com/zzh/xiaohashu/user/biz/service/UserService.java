package com.zzh.xiaohashu.user.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.biz.model.dto.FindUserProfileReqDTO;
import com.zzh.xiaohashu.user.biz.model.vo.FindUserProfileRspVO;
import com.zzh.xiaohashu.user.dto.req.*;
import com.zzh.xiaohashu.user.biz.model.dto.UpdateUserInfoReqDTO;
import com.zzh.xiaohashu.user.dto.resp.FindUserByIdRspVO;
import com.zzh.xiaohashu.user.dto.resp.FindUserByPhoneRspVO;

import java.util.List;

/**
 * @Description: 用户业务
 * @Author: zzh
 * @Date: 2022/3/21 10:09
 */
public interface UserService {
    /**
     * 更新用户信息
     *
     * @param updateUserInfoReqDTO
     * @return
     */
    Response<?> updateUserInfo(UpdateUserInfoReqDTO updateUserInfoReqDTO);

    /**
     * 用户注册
     *
     * @param registerUserReqDTO
     * @return
     */
    Response<Long> register(RegisterUserReqDTO registerUserReqDTO);

    /**
     * 根据手机号查询用户信息
     *
     * @param findUserByPhoneReqDTO
     * @return
     */
    Response<FindUserByPhoneRspVO>findByPhone(FindUserByPhoneReqDTO findUserByPhoneReqDTO);

    /**
     * 修改密码
     *
     * @param updateUserPasswordReqDTO
     * @return
     */
    Response<Void> updatePassword(UpdateUserPasswordReqDTO updateUserPasswordReqDTO);

    /**
     * 根据用户 ID 查询用户信息
     *
     * @param findUserByIdReqDTO
     * @return
     */
    Response<FindUserByIdRspVO> findById(FindUserByIdReqDTO findUserByIdReqDTO);

    /**
     * 批量根据用户 ID 查询用户信息
     *
     * @param findUsersByIdsReqDTO
     * @return
     */
    Response<List<FindUserByIdRspVO>> findByIds(FindUsersByIdsReqDTO findUsersByIdsReqDTO);

    /**
     * 获取用户主页信息
     *
     * @return
     */
    Response<FindUserProfileRspVO> findUserProfile(FindUserProfileReqDTO findUserProfileReqDTO);
}
