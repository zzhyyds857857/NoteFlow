package com.zzh.xiaohashu.user.relation.biz.model.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author zzh
 * @description: 查询用户关注列表响应参数
 * @date 2026/5/16 10:05
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FindFollowingUserRspVO {
    private Long userId;

    private String avatar;

    private String nickname;

    private String introduction;
}
