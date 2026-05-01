package com.zzh.xiaohashu.auth.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

@Getter
@AllArgsConstructor
public enum LoginTypeEnum {
    // 验证码
    VERIFICATION_CODE(1),
    // 密码
    PASSWORD(2);

    //初始化每个枚举项的值
    private final Integer value;

    //自定义 valueOf 方法 值 → 枚举
    public static LoginTypeEnum valueOf(Integer code) {
        for (LoginTypeEnum loginTypeEnum : LoginTypeEnum.values()) {
            //返回所有枚举项的数组 相当于遍历 [VERIFICATION_CODE, PASSWORD]
            if (Objects.equals(code, loginTypeEnum.getValue())) {//获取当前枚举项的值
                //如果传入的 code 等于当前枚举项的值，就返回该枚举实例
                return loginTypeEnum;
            }
        }
        return null;
    }
}
