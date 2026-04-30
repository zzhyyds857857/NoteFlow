package com.zzh.xiaohashu.auth.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.auth.constant.RedisKeyConstants;
import com.zzh.xiaohashu.auth.enums.ResponseCodeEnum;
import com.zzh.xiaohashu.auth.model.dto.verificationcode.SendVerificationCodeReqDTO;
import com.zzh.xiaohashu.auth.service.VerificationCodeService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class VerificationCodeServiceImpl implements VerificationCodeService {
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Override
    public Response<?> send(SendVerificationCodeReqDTO sendVerificationCodeReqDTO) {
        /**
         * 1. 校验手机号
         * 2. 验证码是否已发送
         * 3. 生成验证码
         * 4. 调用第三方短信发送服务
         * 5. 保存验证码
         */
        // 手机号
        String phone = sendVerificationCodeReqDTO.getPhone();

        // 构建验证码 redis key
        String key = RedisKeyConstants.buildVerificationCodeKey(phone);

        // 判断是否已发送验证码
        Boolean isSent = redisTemplate.hasKey(key);
        if(isSent){
            // 若之前发送的验证码未过期，则提示发送频繁
            throw new BizException(ResponseCodeEnum.VERIFICATION_CODE_SEND_FREQUENTLY);
        }

        // 生成 6 位随机数字验证码
        String verificationCode = RandomUtil.randomNumbers(6);

        // todo: 调用第三方短信发送服务

        log.info("==> 手机号: {}, 已发送验证码：【{}】", phone, verificationCode);

        // 存储验证码到 redis, 并设置过期时间为 3 分钟
        redisTemplate.opsForValue().set(key, verificationCode, 3, TimeUnit.MINUTES);

        return Response.success();
    }
}
