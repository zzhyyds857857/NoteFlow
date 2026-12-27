package com.zzh.noteflow.auth.service.impl;

import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.auth.constant.RedisKeyConstants;
import com.zzh.noteflow.auth.enums.ResponseCodeEnum;
import com.zzh.noteflow.auth.model.dto.verificationcode.SendVerificationCodeReqDTO;
import com.zzh.noteflow.auth.sms.AliyunSmsHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * VerificationCodeServiceImpl 零依赖单元测试：
 * 1. Redis 中已有未过期验证码时，触发频控抛 VERIFICATION_CODE_SEND_FREQUENTLY；
 * 2. 正常发送时生成 6 位数字验证码、异步调用短信助手并写入 Redis 15 分钟 TTL。
 */
@ExtendWith(MockitoExtension.class)
class VerificationCodeServiceImplTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private ThreadPoolTaskExecutor taskExecutor;

    @Mock
    private AliyunSmsHelper aliyunSmsHelper;

    @InjectMocks
    private VerificationCodeServiceImpl verificationCodeService;

    @Test
    void send_whenCodeAlreadyExists_shouldThrowFrequentSendException() {
        String phone = "13900139000";
        String key = RedisKeyConstants.buildVerificationCodeKey(phone);
        when(redisTemplate.hasKey(key)).thenReturn(true);

        BizException ex = assertThrows(BizException.class, () -> verificationCodeService.send(
                SendVerificationCodeReqDTO.builder().phone(phone).build()));

        assertEquals(ResponseCodeEnum.VERIFICATION_CODE_SEND_FREQUENTLY.getErrorCode(), ex.getErrorCode());
        verify(aliyunSmsHelper, never()).sendMessage(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void send_whenNotSentYet_shouldGenerateSixDigitCodeSendSmsAndStoreInRedis() {
        String phone = "13900139001";
        String key = RedisKeyConstants.buildVerificationCodeKey(phone);
        when(redisTemplate.hasKey(key)).thenReturn(false);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        doAnswer(inv -> {
            Runnable r = inv.getArgument(0);
            r.run();
            return null;
        }).when(taskExecutor).submit(any(Runnable.class));

        Response<Void> rsp = verificationCodeService.send(SendVerificationCodeReqDTO.builder().phone(phone).build());

        assertTrue(rsp.isSuccess());
        ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(eq(key), codeCaptor.capture(), eq(15L), eq(TimeUnit.MINUTES));

        String generatedCode = codeCaptor.getValue();
        assertNotNull(generatedCode);
        assertTrue(generatedCode.matches("\\d{6}"), "验证码应为 6 位数字");

        ArgumentCaptor<String> paramCaptor = ArgumentCaptor.forClass(String.class);
        verify(aliyunSmsHelper).sendMessage(anyString(), eq("100001"), eq(phone), paramCaptor.capture());
        assertTrue(paramCaptor.getValue().contains(generatedCode));
    }
}
