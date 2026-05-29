package com.zzh.xiaohashu.count.biz.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author zzh
 * @description 评论级别枚举
 * @date 2021/1/27
 */
@Getter
@AllArgsConstructor
public enum CommentLevelEnum {
    // 一级评论
    ONE(1),
    // 二级评论
    TWO(2),
    ;

    private final Integer code;

}
