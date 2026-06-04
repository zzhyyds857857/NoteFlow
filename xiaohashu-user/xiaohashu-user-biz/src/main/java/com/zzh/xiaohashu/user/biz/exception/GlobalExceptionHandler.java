package com.zzh.xiaohashu.user.biz.exception;

import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.biz.enums.ResponseCodeEnum;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Optional;

/**
 * 用户模块全局异常处理器
 * 使用 @ControllerAdvice 注解，自动捕获所有 Controller 层抛出的异常
 * 统一返回格式：Response.fail(errorCode, errorMessage)
 *
 * @author zzh
 * @date 2026-05-08
 */
@ControllerAdvice// 全局捕获 Controller 抛出的异常
@Slf4j
public class GlobalExceptionHandler {

    // ==================== 通用异常处理 ====================

    /**
     * 捕获自定义业务异常
     * 适用于：主动抛出的 BizException，用于业务逻辑校验失败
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
     * 适用于：Controller 方法参数使用了 @Valid 注解，但校验失败
     * 例如：DTO 字段上有 @NotNull、@Email 等注解
     *
     * @param request HTTP 请求对象
     * @param e       方法参数校验异常
     * @return 统一响应结果（包含具体哪个字段校验失败）
     */
    @ExceptionHandler({
            MethodArgumentNotValidException.class,//@RequestBody + @Valid → 失败 → MethodArgumentNotValidException
            BindException.class//无 @RequestBody + @Valid → 失败 → BindException
    })
    @ResponseBody
    public Response<Object> handleControllerException(HttpServletRequest request, Throwable e) {
        // 参数错误异常码
        String errorCode = ResponseCodeEnum.PARAM_NOT_VALID.getErrorCode();

        // 声明一个 BindingResult 变量，用于存储参数校验的错误结果
        BindingResult bindingResult = null;

        // 检查异常类型，并强制类型转换，获取绑定结果
        if (e instanceof MethodArgumentNotValidException) {
            bindingResult = (((MethodArgumentNotValidException) e)).getBindingResult();
        } else if (e instanceof BindException) {
            bindingResult = ((BindException) e).getBindingResult();
        }


        StringBuilder sb = new StringBuilder();

        // 获取校验不通过的字段，并组合错误信息，格式为： email 邮箱格式不正确, 当前值: '123124qq.com';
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

        // 错误信息
        String errorMessage = sb.toString();

        log.warn("{} request error, errorCode: {}, errorMessage: {}", request.getRequestURI(), errorCode, errorMessage);

        return Response.fail(errorCode, errorMessage);
    }

    /**
     * 捕获非法参数异常
     * 适用于：代码中手动抛出 new IllegalArgumentException("xxx")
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

    // ==================== 兜底异常处理 ====================

    /**
     * 捕获其他未处理的异常（兜底）
     * 注意：这个处理器必须放在最后，作为"兜底"方案
     * 避免覆盖前面更具体的异常处理器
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
