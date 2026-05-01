package com.zzh.framework.common.eumns;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @Description: 逻辑删除枚举
 * @Author: zzh
 * @Date: 2023/3/7
 */
@Getter
@AllArgsConstructor
public enum DeletedEnum {

    YES(true),
    NO(false);

    private final Boolean value;
}