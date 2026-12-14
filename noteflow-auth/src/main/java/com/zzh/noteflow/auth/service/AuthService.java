package com.zzh.noteflow.auth.service;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.auth.model.dto.user.UpdatePasswordReqDTO;
import com.zzh.noteflow.auth.model.dto.user.UserLoginReqDTO;

public interface AuthService {
    Response<String>loginAndRegister(UserLoginReqDTO userLoginReqDTO);

    Response<Void> logout();

    Response<Void>updatePassword(UpdatePasswordReqDTO updatePasswordReqDTO);
}
