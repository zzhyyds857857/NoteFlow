package com.zzh.xiaohashu.user.dto.resp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @Description: 通过手机号查询用户响应参数
 * @Author: zzh
 * @Date: 2022/3/21 10:07
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FindUserByPhoneRspVO {
    private Long id;

    private String password;
}
