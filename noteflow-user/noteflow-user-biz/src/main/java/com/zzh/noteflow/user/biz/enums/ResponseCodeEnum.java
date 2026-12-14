package com.zzh.noteflow.user.biz.enums;

import com.zzh.framework.common.exception.BaseExceptionInterface;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用户模块响应码枚举
 * <p>
 * 错误码规范：
 * - USER-10xxx: 通用异常（系统错误、参数错误等）
 * - USER-20xxx: 业务异常（用户相关操作）
 * </p>
 *
 * @author zzh
 * @date 2026-05-08
 */
@Getter
@AllArgsConstructor
public enum ResponseCodeEnum implements BaseExceptionInterface {

    // ==================== 通用异常状态码 (10xxx) ====================

    /**
     * 系统内部错误
     */
    SYSTEM_ERROR("USER-10000", "出错啦，后台小哥正在努力修复中..."),

    /**
     * 参数校验失败
     */
    PARAM_NOT_VALID("USER-10001", "参数错误"),

    // ==================== 业务异常状态码 (20xxx) ====================

    /**
     * 用户不存在
     */
    USER_NOT_FOUND("USER-20000", "用户不存在"),

    /**
     * 用户名已存在
     */
    USERNAME_ALREADY_EXISTS("USER-20001", "用户名已存在"),

    /**
     * 手机号已注册
     */
    PHONE_ALREADY_REGISTERED("USER-20002", "手机号已注册"),

    /**
     * 邮箱已注册
     */
    EMAIL_ALREADY_REGISTERED("USER-20003", "邮箱已注册"),

    /**
     * 密码错误
     */
    PASSWORD_ERROR("USER-20004", "密码错误"),

    /**
     * 用户状态异常（被禁用/锁定）
     */
    USER_STATUS_ABNORMAL("USER-20005", "用户状态异常，请联系管理员"),


    NICK_NAME_VALID_FAIL("USER-20006", "昵称请设置2-24个字符，不能使用@《/等特殊字符"),
    NOTEFLOW_ID_VALID_FAIL("USER-20007", "NoteFlow号请设置6-15个字符，仅可使用英文（必须）、数字、下划线"),
    SEX_VALID_FAIL("USER-20008", "性别错误"),
    INTRODUCTION_VALID_FAIL("USER-20009", "个人简介请设置1-100个字符"),
    UPLOAD_AVATAR_FAIL("USER-20010", "头像上传失败"),
    UPLOAD_BACKGROUND_IMG_FAIL("USER-20011", "背景图上传失败"),
    CANT_UPDATE_OTHER_USER_PROFILE("USER-20012", "无权限修改他人用户信息"),
    ;

    /**
     * 错误码（用于前端识别具体错误类型）
     */
    private final String errorCode;

    /**
     * 错误信息（展示给用户的友好提示）
     */
    private final String errorMessage;
}
