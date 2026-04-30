package com.zzh.framework.common.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PhoneNumberValidator implements ConstraintValidator<PhoneNumber,String> {
    //自定义注解 (@PhoneNumber)
    //    ↓
    //约束验证器 (PhoneNumberValidator implements ConstraintValidator)
    //    ↓
    //校验引擎 (Hibernate Validator)
    //    ↓
    //自动触发校验 (@Valid)
    @Override
    public void initialize(PhoneNumber constraintAnnotation) {
    }

    @Override
    public boolean isValid(String phoneNumber, ConstraintValidatorContext constraintValidatorContext) {
        return phoneNumber!=null&&phoneNumber.matches("^1[3-9]\\d{9}$");
    }
}
