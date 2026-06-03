package com.zzh.xiaohashu.comment.biz.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author zzh
 * @description 评论点赞、取消点赞 Type
 * @date 2022/3/23 11:05
 */
@Getter
@AllArgsConstructor
public enum LikeUnlikeCommentTypeEnum {
    // 点赞
    LIKE(1),
    // 取消点赞
    UNLIKE(0),
    ;

    private final Integer code;

}
