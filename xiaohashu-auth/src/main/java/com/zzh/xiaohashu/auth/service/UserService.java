package com.zzh.xiaohashu.auth.service;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.auth.model.dto.user.UserLoginReqDTO;

public interface UserService {
    Response<String>loginAndRegister(UserLoginReqDTO userLoginReqDTO);

    Response<Void> logout(Long userId);
}
