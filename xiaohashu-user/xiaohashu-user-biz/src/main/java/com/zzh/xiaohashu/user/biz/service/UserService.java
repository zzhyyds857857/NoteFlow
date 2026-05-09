package com.zzh.xiaohashu.user.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.biz.model.dto.UpdateUserInfoReqDTO;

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
}
