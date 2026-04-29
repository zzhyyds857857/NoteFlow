package com.zzh.xiaohashu.auth.controller;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder//创建构造器
public class User {
    /**
     * 昵称
     */
    @NotBlank(message = "昵称不能为空")//@NotBlank 校验规则 仅字符串 非null、非空、非全空格 message：校验失败提示信息
    private String nickName;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
