package com.zzh.noteflow.auth.service.impl;

import cn.dev33.satoken.stp.SaTokenInfo;
import cn.dev33.satoken.stp.StpUtil;
import com.google.common.base.Preconditions;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.auth.constant.RedisKeyConstants;
import com.zzh.noteflow.auth.enums.LoginTypeEnum;
import com.zzh.noteflow.auth.enums.ResponseCodeEnum;
import com.zzh.noteflow.auth.model.dto.user.UpdatePasswordReqDTO;
import com.zzh.noteflow.auth.model.dto.user.UserLoginReqDTO;
import com.zzh.noteflow.auth.rpc.UserRpcService;
import com.zzh.noteflow.auth.service.AuthService;
import com.zzh.noteflow.user.dto.resp.FindUserByPhoneRspVO;
import io.micrometer.common.util.StringUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.Objects;


@Service
@Slf4j
public class AuthServiceImpl implements AuthService {
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private PasswordEncoder passwordEncoder;
    @Resource
    private UserRpcService userRpcService;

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
                /*if(StringUtils.isBlank(verificationCode)){
                    return Response.fail(ResponseCodeEnum.PARAM_NOT_VALID.getErrorCode(), "验证码不能为空");
                }*/
                Preconditions.checkArgument(StringUtils.isNotBlank(verificationCode), "验证码不能为空");

                // 构建验证码 Redis Key
                String key = RedisKeyConstants.buildVerificationCodeKey(phone);
                // 查询存储在 Redis 中该用户的登录验证码
                String sentCode = (String) redisTemplate.opsForValue().get(key);

                // 判断用户提交的验证码，与 Redis 中的验证码是否一致
                if(Objects.isNull(sentCode)||!verificationCode.equals(sentCode)){
                    throw new BizException(ResponseCodeEnum.VERIFICATION_CODE_ERROR);
                }

                // RPC: 调用用户服务，注册用户  Feign调用 user/register
                Long userIdTmp = userRpcService.registerUser(phone);

                // 若调用用户服务，返回的用户 ID 为空，则提示登录失败
                if (Objects.isNull(userIdTmp)) {
                    throw new BizException(ResponseCodeEnum.LOGIN_FAIL);
                }

                userId = userIdTmp;
                break;

            case PASSWORD:
                String password = userLoginReqDTO.getPassword();

                FindUserByPhoneRspVO findUserByPhoneRspVO = userRpcService.findUserByPhone(phone);

                // 判断该手机号是否注册
                if (Objects.isNull(findUserByPhoneRspVO)) {
                    throw new BizException(ResponseCodeEnum.USER_NOT_FOUND);
                }

                // 拿到密文密码
                String encodePassword = findUserByPhoneRspVO.getPassword();

                // 匹配密码是否一致
                boolean isPasswordCorrect = passwordEncoder.matches(password, encodePassword);

                // 如果不正确，则抛出业务异常，提示用户名或者密码不正确
                if (!isPasswordCorrect) {
                    throw new BizException(ResponseCodeEnum.PHONE_OR_PASSWORD_ERROR);
                }

                userId = findUserByPhoneRspVO.getId();
                break;
            default:
                break;
        }
        // SaToken 登录用户，并返回 token 令牌
        StpUtil.login(userId);

        // 获取 Token 令牌
        SaTokenInfo tokenInfo = StpUtil.getTokenInfo();

        // 返回 Token 令牌
        return Response.success(tokenInfo.getTokenValue());
    }

    /**
     * 退出登录
     * @return
     */
    @Override
    public Response<Void> logout() {
        // 1. 从 ThreadLocal 拿 userId（你自己的上下文）
        Long userId = LoginUserContextHolder.getUserId();

        // 2. 关键：如果 userId 为空，直接返回，不执行登出
        if (userId == null) {
            log.info("用户未登录，无需登出");
            return Response.success();
        }

        log.info("==> 用户退出登录, userId: {}", userId);

        // 3. 按 userId 登出（安全）
        StpUtil.logout(userId);

        return Response.success();
    }

    /**
     * 修改密码
     * @param updatePasswordReqDTO
     * @return
     */
    @Override
    public Response<Void> updatePassword(UpdatePasswordReqDTO updatePasswordReqDTO) {
        // 新密码
        String newPassword = updatePasswordReqDTO.getNewPassword();
        // 密码加密
        String encodePassword = passwordEncoder.encode(newPassword);

        // RPC: 调用用户服务：更新密码
        userRpcService.updatePassword(encodePassword);

        return Response.success();
    }




    /**
     * 注册用户
     * @param phone
     * @return
     *//*

     @Resource
    private UserDOMapper userDOMapper;
    @Resource
    private UserRoleDOMapper userRoleDOMapper;
    @Resource
    private TransactionTemplate transactionTemplate;//编程式事务
    @Resource
    private RoleDOMapper roleDOMapper;

    @Transactional(rollbackFor = Exception.class)
    public Long registerUser(String phone) {
        return transactionTemplate.execute(status -> {
            //Spring 拿到 PlatformTransactionManager 事务管理器
            //手动获取数据库连接，关闭自动提交 autoCommit=false
            //执行你lambda里的数据库业务代码 如果正常走完：手动 commit 提交
            //如果捕获异常、标记 status.setRollbackOnly()：手动rollback 回滚
            try {
                // 获取全局自增的NoteFlow ID 如果key不存在，Redis会先将其设为0，然后执行+1操作
                Long noteflowId = redisTemplate.opsForValue().increment(RedisKeyConstants.NOTEFLOW_ID_GENERATOR_KEY);
                
                String defaultPassword = "123456";
                String encodedPassword = passwordEncoder.encode(defaultPassword);
                
                UserDO userDO = UserDO.builder()
                        .phone(phone)
                        .noteflowId(String.valueOf(noteflowId))// 自动生成NoteFlow 号 ID
                        .nickname("NoteFlow用户" + noteflowId)// 自动生成昵称, 如：NoteFlow用户10000
                        .password(encodedPassword)
                        .status(StatusEnum.ENABLE.getValue())// 状态为启用
                        .createTime(LocalDateTime.now())
                        .updateTime(LocalDateTime.now())
                        .isDeleted(DeletedEnum.NO.getValue())// 逻辑删除
                        .build();

                // 添加入库
                userDOMapper.insert(userDO);

                // 获取刚刚添加入库的用户 ID
                Long userId = userDO.getId();

                // 给该用户分配一个默认角色
                UserRoleDO userRoleDO = UserRoleDO.builder()
                        .userId(userId)
                        .roleId(RoleConstants.COMMON_USER_ROLE_ID)
                        .createTime(LocalDateTime.now())
                        .updateTime(LocalDateTime.now())
                        .isDeleted(DeletedEnum.NO.getValue())
                        .build();

                userRoleDOMapper.insert(userRoleDO);

                RoleDO roleDO = roleDOMapper.selectByPrimaryKey(RoleConstants.COMMON_USER_ROLE_ID);

                // 将该用户的角色 ID 存入 Redis 中，指定初始容量为 1，这样可以减少在扩容时的性能开销
                List<String> roles = new ArrayList<>(1);
                roles.add(roleDO.getRoleKey());
                String userRoleKey = RedisKeyConstants.buildUserRoleKey(userId);
                redisTemplate.opsForValue().set(userRoleKey, JsonUtils.toJsonString(roles));

                return userId;
            } catch (Exception e) {
                status.setRollbackOnly(); // 标记事务为回滚
                log.error("==> 系统注册用户异常: ", e);
                return null;
            }
        });
    }*/
}
