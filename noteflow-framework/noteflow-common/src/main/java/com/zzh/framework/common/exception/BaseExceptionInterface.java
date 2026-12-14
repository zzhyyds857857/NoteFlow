package com.zzh.framework.common.exception;

/**
 * @Description: 异常接口
 * @Author: zzh
 * @Date: 2022/1/17 11:05
 */
public interface BaseExceptionInterface {
    // 获取异常码
    String getErrorCode();

    // 获取异常信息
    String getErrorMessage();
}
