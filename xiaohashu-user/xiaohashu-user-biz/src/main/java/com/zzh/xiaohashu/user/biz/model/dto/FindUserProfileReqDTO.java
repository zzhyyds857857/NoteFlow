package com.zzh.xiaohashu.user.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author zzh
 * @description 获取用户主页信息请求参数
 * @date 2021/1/27
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FindUserProfileReqDTO {

    /**
     * 用户 ID
     */
    private Long userId;
}
