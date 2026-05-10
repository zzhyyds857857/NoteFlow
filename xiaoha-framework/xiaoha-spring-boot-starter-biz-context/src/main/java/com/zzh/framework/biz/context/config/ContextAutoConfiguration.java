package com.zzh.framework.biz.context.config;

import com.zzh.framework.biz.context.filter.HeaderUserId2ContextFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

/**
 * 用户上下文自动配置类
 *
 * @author zzh
 * @date 2022/3/21
 */
@AutoConfiguration
public class ContextAutoConfiguration {
    
    /**
     * 注册 HeaderUserId2ContextFilter
     */
    @Bean
    public FilterRegistrationBean<HeaderUserId2ContextFilter> headerUserId2ContextFilter() {
        //创建 Filter 注册包装器
        FilterRegistrationBean<HeaderUserId2ContextFilter> registration = new FilterRegistrationBean<>();
        //设置具体的 Filter 实例
        registration.setFilter(new HeaderUserId2ContextFilter());
        //设置拦截路径
        registration.addUrlPatterns("/*");
        //设置执行顺序
        registration.setOrder(1);
        //设置 Filter 名称
        registration.setName("headerUserId2ContextFilter");
        return registration;
    }
}
