package com.zzh.noteflow.auth.service.impl;

import cn.dev33.satoken.stp.SaTokenInfo;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.StpUtil;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.auth.constant.RedisKeyConstants;
import com.zzh.noteflow.auth.enums.LoginTypeEnum;
import com.zzh.noteflow.auth.enums.ResponseCodeEnum;
import com.zzh.noteflow.auth.model.dto.user.UpdatePasswordReqDTO;
import com.zzh.noteflow.auth.model.dto.user.UserLoginReqDTO;
import com.zzh.noteflow.auth.rpc.UserRpcService;
import com.zzh.noteflow.user.dto.resp.FindUserByPhoneRspVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * AuthServiceImpl 零依赖单元测试：
 * 1. 验证码登录：成功签发 Sa-Token、验证码不一致抛 VERIFICATION_CODE_ERROR、RPC 注册返回空抛 LOGIN_FAIL；
 * 2. 密码登录：校验用户存在性与密文匹配，成功签发 Token，失败抛对应业务异常；
 * 3. 登出：未登录态幂等直接成功，已登录态调用 StpUtil.logout(userId)；
 * 4. 修改密码：BCrypt 编码后经 RPC 更新。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserRpcService userRpcService;

    @Mock
    private StpLogic mockStpLogic;

    @InjectMocks
    private AuthServiceImpl authService;

    private StpLogic originalStpLogic;

    @BeforeEach
    void setUp() {
        originalStpLogic = StpUtil.stpLogic;
        StpUtil.setStpLogic(mockStpLogic);
    }

    @AfterEach
    void tearDown() {
        StpUtil.setStpLogic(originalStpLogic);
        LoginUserContextHolder.remove();
    }

    @Test
    void loginAndRegister_withValidVerificationCode_shouldLoginAndReturnToken() {
        String phone = "13800138000";
        String key = RedisKeyConstants.buildVerificationCodeKey(phone);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(key)).thenReturn("123456");
        when(userRpcService.registerUser(phone)).thenReturn(1001L);

        SaTokenInfo tokenInfo = new SaTokenInfo();
        tokenInfo.setTokenValue("token-otp-1001");
        when(mockStpLogic.getTokenInfo()).thenReturn(tokenInfo);

        Response<String> rsp = authService.loginAndRegister(UserLoginReqDTO.builder()
                .phone(phone)
                .code("123456")
                .type(LoginTypeEnum.VERIFICATION_CODE.getValue())
                .build());

        assertTrue(rsp.isSuccess());
        assertEquals("token-otp-1001", rsp.getData());
        verify(mockStpLogic).login(1001L);
    }

    @Test
    void loginAndRegister_withMismatchVerificationCode_shouldThrowBizException() {
        String phone = "13800138000";
        String key = RedisKeyConstants.buildVerificationCodeKey(phone);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(key)).thenReturn("654321");

        BizException ex = assertThrows(BizException.class, () -> authService.loginAndRegister(UserLoginReqDTO.builder()
                .phone(phone)
                .code("123456")
                .type(LoginTypeEnum.VERIFICATION_CODE.getValue())
                .build()));

        assertEquals(ResponseCodeEnum.VERIFICATION_CODE_ERROR.getErrorCode(), ex.getErrorCode());
        verify(userRpcService, never()).registerUser(anyString());
    }

    @Test
    void loginAndRegister_whenRegisterRpcReturnsNull_shouldThrowLoginFail() {
        String phone = "13800138001";
        String key = RedisKeyConstants.buildVerificationCodeKey(phone);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(key)).thenReturn("888888");
        when(userRpcService.registerUser(phone)).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> authService.loginAndRegister(UserLoginReqDTO.builder()
                .phone(phone)
                .code("888888")
                .type(LoginTypeEnum.VERIFICATION_CODE.getValue())
                .build()));

        assertEquals(ResponseCodeEnum.LOGIN_FAIL.getErrorCode(), ex.getErrorCode());
    }

    @Test
    void loginAndRegister_withPassword_shouldValidateUserAndPassword() {
        String phone = "13800138002";
        when(userRpcService.findUserByPhone(phone)).thenReturn(null);

        BizException notFound = assertThrows(BizException.class, () -> authService.loginAndRegister(UserLoginReqDTO.builder()
                .phone(phone)
                .password("raw-pass")
                .type(LoginTypeEnum.PASSWORD.getValue())
                .build()));
        assertEquals(ResponseCodeEnum.USER_NOT_FOUND.getErrorCode(), notFound.getErrorCode());

        FindUserByPhoneRspVO user = FindUserByPhoneRspVO.builder().id(2002L).password("encoded-pass").build();
        when(userRpcService.findUserByPhone(phone)).thenReturn(user);
        when(passwordEncoder.matches("wrong-pass", "encoded-pass")).thenReturn(false);

        BizException wrongPwd = assertThrows(BizException.class, () -> authService.loginAndRegister(UserLoginReqDTO.builder()
                .phone(phone)
                .password("wrong-pass")
                .type(LoginTypeEnum.PASSWORD.getValue())
                .build()));
        assertEquals(ResponseCodeEnum.PHONE_OR_PASSWORD_ERROR.getErrorCode(), wrongPwd.getErrorCode());

        when(passwordEncoder.matches("right-pass", "encoded-pass")).thenReturn(true);
        SaTokenInfo tokenInfo = new SaTokenInfo();
        tokenInfo.setTokenValue("token-pwd-2002");
        when(mockStpLogic.getTokenInfo()).thenReturn(tokenInfo);

        Response<String> rsp = authService.loginAndRegister(UserLoginReqDTO.builder()
                .phone(phone)
                .password("right-pass")
                .type(LoginTypeEnum.PASSWORD.getValue())
                .build());

        assertTrue(rsp.isSuccess());
        assertEquals("token-pwd-2002", rsp.getData());
        verify(mockStpLogic).login(2002L);
    }

    @Test
    void logout_shouldSkipWhenNotLoggedInAndCallStpUtilWhenLoggedIn() {
        Response<Void> noLoginRsp = authService.logout();
        assertTrue(noLoginRsp.isSuccess());
        verify(mockStpLogic, never()).logout(any());

        LoginUserContextHolder.setUserId(3003L);
        Response<Void> loggedInRsp = authService.logout();
        assertTrue(loggedInRsp.isSuccess());
        verify(mockStpLogic).logout(3003L);
    }

    @Test
    void updatePassword_shouldEncodeAndDelegateToUserRpc() {
        when(passwordEncoder.encode("NewPass!2026")).thenReturn("$2a$10$encoded");

        Response<Void> rsp = authService.updatePassword(UpdatePasswordReqDTO.builder()
                .newPassword("NewPass!2026")
                .build());

        assertTrue(rsp.isSuccess());
        verify(userRpcService).updatePassword("$2a$10$encoded");
    }
}
