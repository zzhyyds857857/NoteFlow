package com.zzh.framework.common.validator;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

//指定自定义注解 ElementType.METHOD：可以应用于方法 ElementType.FIELD：可以应用于字段 ElementType.ANNOTATION_TYPE：可以应用于其他注解 ElementType.PARAMETER：可以应用于方法参数
@Target({ ElementType.METHOD, ElementType.FIELD, ElementType.ANNOTATION_TYPE, ElementType.PARAMETER })
@Retention(RetentionPolicy.RUNTIME)//表示该注解在运行时仍然可用
@Constraint(validatedBy = PhoneNumberValidator.class)//指定关联的验证器类 即自定义注解@PhoneNumber使用PhoneNumberValidator类进行校验
public @interface PhoneNumber {
    String message() default "手机号格式不正确, 需为 11 位数字";
    //message 元素用于定义验证失败时的错误消息。在使用注解时可以覆盖默认消息。default 关键字用于提供该元素的默认值。


    Class<?>[] groups() default {};//用于校验分组，默认为空数组 允许将校验规则分组，在不同场景下选择性启用某些校验


    Class<? extends Payload>[] payload() default {};//用于携带额外元数据，默认为空数组
}
