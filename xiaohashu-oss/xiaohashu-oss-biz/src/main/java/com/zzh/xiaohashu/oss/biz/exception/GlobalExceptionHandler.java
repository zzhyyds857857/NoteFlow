package com.zzh.xiaohashu.oss.biz.exception;

import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.oss.biz.enums.ResponseCodeEnum;
import io.minio.errors.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.util.Optional;

/**
 * OSS 模块全局异常处理器
 * <p>
 * 使用 @ControllerAdvice 注解，自动捕获所有 Controller 层抛出的异常
 * 统一返回格式：Response.fail(errorCode, errorMessage)
 * </p>
 *
 * @author zzh
 * @date 2026-05-08
 */
@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    // ==================== 通用异常处理 ====================

    /**
     * 捕获自定义业务异常
     * <p>
     * 适用于：主动抛出的 BizException，用于业务逻辑校验失败
     * </p>
     *
     * @param request HTTP 请求对象（用于获取请求路径）
     * @param e       业务异常对象
     * @return 统一响应结果
     */
    @ExceptionHandler({BizException.class})
    @ResponseBody
    public Response<Object> handleBizException(HttpServletRequest request, BizException e) {
        log.warn("{} request fail, errorCode: {}, errorMessage: {}",
                request.getRequestURI(), e.getErrorCode(), e.getErrorMessage());
        return Response.fail(e);
    }

    /**
     * 捕获参数校验异常（@Valid/@Validated）
     * <p>
     * 适用于：Controller 方法参数使用了 @Valid 注解，但校验失败
     * 例如：DTO 字段上有 @NotNull、@Email 等注解
     * </p>
     *
     * @param request HTTP 请求对象
     * @param e       方法参数校验异常
     * @return 统一响应结果（包含具体哪个字段校验失败）
     */
    @ExceptionHandler({MethodArgumentNotValidException.class})
    @ResponseBody
    public Response<Object> handleMethodArgumentNotValidException(
            HttpServletRequest request,
            MethodArgumentNotValidException e) {

        String errorCode = ResponseCodeEnum.PARAM_NOT_VALID.getErrorCode();
        BindingResult bindingResult = e.getBindingResult();
        StringBuilder sb = new StringBuilder();

        // 拼接所有校验失败的字段信息
        Optional.ofNullable(bindingResult.getFieldErrors()).ifPresent(errors -> {
            errors.forEach(error ->
                    sb.append(error.getField())              // 字段名
                            .append(" ")
                            .append(error.getDefaultMessage()) // 校验失败原因
                            .append(", 当前值: '")
                            .append(error.getRejectedValue())  // 用户提交的错误值
                            .append("'; ")
            );
        });

        String errorMessage = sb.toString();
        log.warn("{} request error, errorCode: {}, errorMessage: {}",
                request.getRequestURI(), errorCode, errorMessage);

        return Response.fail(errorCode, errorMessage);
    }

    /**
     * 捕获非法参数异常
     * <p>
     * 适用于：代码中手动抛出 new IllegalArgumentException("xxx")
     * </p>
     *
     * @param request HTTP 请求对象
     * @param e       非法参数异常
     * @return 统一响应结果
     */
    @ExceptionHandler({IllegalArgumentException.class})
    @ResponseBody
    public Response<Object> handleIllegalArgumentException(
            HttpServletRequest request,
            IllegalArgumentException e) {

        String errorCode = ResponseCodeEnum.PARAM_NOT_VALID.getErrorCode();
        String errorMessage = e.getMessage();

        log.warn("{} request error, errorCode: {}, errorMessage: {}",
                request.getRequestURI(), errorCode, errorMessage);

        return Response.fail(errorCode, errorMessage);
    }

    // ==================== 文件上传相关异常 ====================

    /**
     * 捕获文件大小超出限制异常
     * <p>
     * 适用于：上传文件超过 spring.servlet.multipart.max-file-size 配置
     * </p>
     *
     * @param request HTTP 请求对象
     * @param e       文件超大异常
     * @return 统一响应结果
     */
    @ExceptionHandler({MaxUploadSizeExceededException.class})
    @ResponseBody
    public Response<Object> handleMaxUploadSizeExceededException(
            HttpServletRequest request,
            MaxUploadSizeExceededException e) {

        log.warn("{} request fail, errorMessage: 文件大小超出限制", request.getRequestURI());
        return Response.fail(ResponseCodeEnum.FILE_SIZE_EXCEEDED);
    }

    /**
     * 捕获文件上传解析异常
     * <p>
     * 适用于：multipart/form-data 格式错误、文件读取失败等
     * </p>
     *
     * @param request HTTP 请求对象
     * @param e       文件上传异常
     * @return 统一响应结果
     */
    @ExceptionHandler({MultipartException.class})
    @ResponseBody
    public Response<Object> handleMultipartException(
            HttpServletRequest request,
            MultipartException e) {

        log.warn("{} request fail, errorMessage: {}", request.getRequestURI(), e.getMessage());
        return Response.fail(ResponseCodeEnum.FILE_UPLOAD_FAILED);
    }

    // ==================== MinIO 存储相关异常 ====================

    /**
     * 捕获数据不完整异常
     * <p>
     * 适用于：上传过程中网络中断、数据流提前结束
     * </p>
     */
    @ExceptionHandler({InsufficientDataException.class})
    @ResponseBody
    public Response<Object> handleInsufficientDataException(
            HttpServletRequest request,
            InsufficientDataException e) {

        log.error("{} request fail, errorMessage: 数据不完整", request.getRequestURI(), e);
        return Response.fail(ResponseCodeEnum.FILE_UPLOAD_FAILED);
    }

    /**
     * 捕获 MinIO 错误响应异常
     * <p>
     * 适用于：MinIO 服务器返回明确的错误信息（如权限不足、桶不存在等）
     * </p>
     */
    @ExceptionHandler({ErrorResponseException.class})
    @ResponseBody
    public Response<Object> handleErrorResponseException(
            HttpServletRequest request,
            ErrorResponseException e) {

        log.error("{} request fail, errorCode: {}, errorMessage: {}",
                request.getRequestURI(),
                e.errorResponse().code(),
                e.errorResponse().message());
        return Response.fail(ResponseCodeEnum.STORAGE_SERVICE_ERROR);
    }

    /**
     * 捕获无效响应异常
     * <p>
     * 适用于：MinIO 返回非 XML 格式响应（如端口错误、协议不匹配）
     * 典型场景：连接到 Console 端口而非 API 端口
     * </p>
     */
    @ExceptionHandler({InvalidResponseException.class})
    @ResponseBody
    public Response<Object> handleInvalidResponseException(
            HttpServletRequest request,
            InvalidResponseException e) {

        log.error("{} request fail, errorMessage: 服务器响应异常", request.getRequestURI(), e);
        return Response.fail(ResponseCodeEnum.STORAGE_SERVICE_ERROR);
    }

    /**
     * 捕获 MinIO 服务器内部错误
     * <p>
     * 适用于：MinIO 服务端发生异常（5xx 错误）
     * </p>
     */
    @ExceptionHandler({ServerException.class})
    @ResponseBody
    public Response<Object> handleServerException(
            HttpServletRequest request,
            ServerException e) {

        log.error("{} request fail, errorMessage: MinIO服务器错误", request.getRequestURI(), e);
        return Response.fail(ResponseCodeEnum.STORAGE_SERVICE_ERROR);
    }

    /**
     * 捕获 XML 解析异常
     * <p>
     * 适用于：MinIO 返回的 XML 格式不正确
     * </p>
     */
    @ExceptionHandler({XmlParserException.class})
    @ResponseBody
    public Response<Object> handleXmlParserException(
            HttpServletRequest request,
            XmlParserException e) {

        log.error("{} request fail, errorMessage: XML解析错误", request.getRequestURI(), e);
        return Response.fail(ResponseCodeEnum.STORAGE_SERVICE_ERROR);
    }

    /**
     * 捕获 MinIO 内部异常
     * <p>
     * 适用于：MinIO SDK 内部发生的未分类错误
     * </p>
     */
    @ExceptionHandler({InternalException.class})
    @ResponseBody
    public Response<Object> handleInternalException(
            HttpServletRequest request,
            InternalException e) {

        log.error("{} request fail, errorMessage: MinIO内部错误", request.getRequestURI(), e);
        return Response.fail(ResponseCodeEnum.STORAGE_SERVICE_ERROR);
    }

    // ==================== 兜底异常处理 ====================

    /**
     * 捕获其他未处理的异常（兜底）
     * <p>
     * ⚠️ 注意：这个处理器必须放在最后，作为"兜底"方案
     * 避免覆盖前面更具体的异常处理器
     * </p>
     *
     * @param request HTTP 请求对象
     * @param e       未知异常
     * @return 统一响应结果（通用错误提示）
     */
    @ExceptionHandler({Exception.class})
    @ResponseBody
    public Response<Object> handleOtherException(HttpServletRequest request, Exception e) {
        log.error("{} request error, ", request.getRequestURI(), e);
        return Response.fail(ResponseCodeEnum.SYSTEM_ERROR);
    }
}
