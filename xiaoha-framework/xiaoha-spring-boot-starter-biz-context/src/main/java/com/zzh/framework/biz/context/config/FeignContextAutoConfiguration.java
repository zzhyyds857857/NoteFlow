package com.zzh.framework.biz.context.config;

import com.zzh.framework.biz.context.interceptor.FeignRequestInterceptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
/**
 * @Description: 请求拦截器自动配置
 * @Author: zj
 * @Date: 2023/1/10 16:05
 * @Version: 1.0
 */
@AutoConfiguration
public class FeignContextAutoConfiguration {
    @Bean
    public FeignRequestInterceptor feignRequestInterceptor() {
        return new FeignRequestInterceptor();
    }
}
