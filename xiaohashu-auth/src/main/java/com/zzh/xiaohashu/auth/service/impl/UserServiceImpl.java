package com.zzh.xiaohashu.auth.service.impl;

import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.xiaohashu.auth.constant.RedisKeyConstants;
import com.zzh.xiaohashu.auth.domain.dataobject.UserDO;
import com.zzh.xiaohashu.auth.domain.mapper.UserDOMapper;
import com.zzh.xiaohashu.auth.enums.LoginTypeEnum;
import com.zzh.xiaohashu.auth.enums.ResponseCodeEnum;
import com.zzh.xiaohashu.auth.model.dto.user.UserLoginReqDTO;
import com.zzh.xiaohashu.auth.service.UserService;
import io.micrometer.common.util.StringUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Objects;


@Service
@Slf4j
public class UserServiceImpl implements UserService {
    @Resource
    private RedisTemplate redisTemplate;
    @Resource
    private UserDOMapper userDOMapper;
    @Override
    public Response<String> loginAndRegister(UserLoginReqDTO userLoginReqDTO) {
        String phone = userLoginReqDTO.getPhone();
        Integer type = userLoginReqDTO.getType();

        LoginTypeEnum loginTypeEnum = LoginTypeEnum.valueOf(type);
        Long userId = null;

        // 判断登录类型
        switch (loginTypeEnum){
            case VERIFICATION_CODE:// 验证码登录
                String verificationCode = userLoginReqDTO.getCode();

                // 校验入参验证码是否为空
                if(StringUtils.isBlank(verificationCode)){
                    return Response.fail(ResponseCodeEnum.PARAM_NOT_VALID.getErrorCode(), "验证码不能为空");
                }

                // 构建验证码 Redis Key
                String key = RedisKeyConstants.buildVerificationCodeKey(phone);
                // 查询存储在 Redis 中该用户的登录验证码
                String sentCode = (String) redisTemplate.opsForValue().get(key);

                // 判断用户提交的验证码，与 Redis 中的验证码是否一致
                if(!verificationCode.equals(sentCode)){
                    throw new BizException(ResponseCodeEnum.VERIFICATION_CODE_ERROR);
                }

                // 通过手机号查询记录
                UserDO userDO = userDOMapper.selectByPhone(phone);

                log.info("==> 用户是否注册, phone: {}, userDO: {}", phone, JsonUtils.toJsonString(userDO));

                if(Objects.isNull(userDO)){
                    // 若此用户还没有注册，系统自动注册该用户
                    // todo
                }
                else {
                    // 已注册，则获取其用户 ID
                    userId = userDO.getId();
                }
                break;

            case PASSWORD:
                // todo

                break;
            default:
                break;
        }
        // SaToken 登录用户，并返回 token 令牌
        // todo

        return Response.success("");
    }
}
