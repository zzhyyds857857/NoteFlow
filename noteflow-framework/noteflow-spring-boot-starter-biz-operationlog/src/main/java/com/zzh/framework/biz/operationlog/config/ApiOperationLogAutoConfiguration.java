package com.zzh.framework.biz.operationlog.config;

import com.zzh.framework.biz.operationlog.aspect.ApiOperationLogAspect;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * @Description: 自动配置类
 * @Author: zzh
 * @Date: 2023/1/10
 */
@AutoConfiguration//这是一个SpringBoot自动配置类当项目引入noteflow-spring-boot-starter-biz-operationlog 依赖时，会自动生效
public class ApiOperationLogAutoConfiguration {
    @Bean//将ApiOperationLogAspect注册为Spring容器中的Bean
    public ApiOperationLogAspect apiOperationLogAspect() {
        return new ApiOperationLogAspect();
    }

    //业务模块引入 starter 依赖
    //         ↓
    //当SpringBoot项目启动时
    //         ↓
    //Spring Boot 扫描到自动配置类,会读取到META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports配置文件中的配置类并加载配置类
    //         ↓
    //自动创建 ApiOperationLogAspect Bean对象注册到IOC容器中
    //         ↓
    //AOP 切面生效，拦截 @ApiOperationLog 注解的方法
    //         ↓
    //自动记录请求/响应日志
}
