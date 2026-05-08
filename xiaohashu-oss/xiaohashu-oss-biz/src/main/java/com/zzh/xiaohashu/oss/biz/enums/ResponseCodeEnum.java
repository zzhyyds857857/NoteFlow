package com.zzh.xiaohashu.oss.biz.enums;

import com.zzh.framework.common.exception.BaseExceptionInterface;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * OSS 模块响应码枚举
 * <p>
 * 错误码规范：
 * - OSS-10xxx: 通用异常（系统错误、参数错误等）
 * - OSS-20xxx: 业务异常（文件上传、存储服务相关）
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
    SYSTEM_ERROR("OSS-10000", "出错啦，后台小哥正在努力修复中..."),

    /**
     * 参数校验失败
     */
    PARAM_NOT_VALID("OSS-10001", "参数错误"),

    // ==================== 业务异常状态码 (20xxx) ====================

    /**
     * 文件上传失败（通用）
     */
    FILE_UPLOAD_FAILED("OSS-20000", "文件上传失败"),

    /**
     * 文件大小超出限制
     */
    FILE_SIZE_EXCEEDED("OSS-20001", "文件大小超出限制"),

    /**
     * 文件类型不被允许
     */
    FILE_TYPE_NOT_ALLOWED("OSS-20002", "文件类型不允许"),

    /**
     * 上传的文件为空
     */
    FILE_EMPTY("OSS-20003", "文件不能为空"),

    /**
     * 存储服务异常（MinIO/OSS 连接失败等）
     */
    STORAGE_SERVICE_ERROR("OSS-20004", "存储服务异常"),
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
