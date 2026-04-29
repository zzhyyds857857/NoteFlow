package com.zzh.framework.biz.operationlog.aspect;

import java.lang.annotation.*;

/**
 * @Description: 自定义注解
 * @Author: zzh
 * @Date: 2022/3/23 16:05
 */
@Retention(RetentionPolicy.RUNTIME)//表示这个注解会在运行时保留
@Target(ElementType.METHOD)//表示这个注解只能用在方法上
@Documented//注解表示当生成 JavaDoc 文档时，这个注解会被包含在文档中
public @interface ApiOperationLog {
    /**
     * API描述
     */
    String description() default "";
    //定义注解的一个属性 description：
    //类型为 String
    //description() 是属性的名称，使用时可以这样写：@ApiOperationLog(description = "用户登录")
    //default "" 表示默认值为空字符串，如果使用时不指定该属性，则默认为空
}
