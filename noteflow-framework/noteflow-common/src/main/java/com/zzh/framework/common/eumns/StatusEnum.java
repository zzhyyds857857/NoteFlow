package com.zzh.framework.common.eumns;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
public enum StatusEnum {
    // 启用
    ENABLE(0),
    // 禁用
    DISABLED(1);

    private final Integer value;

    StatusEnum(Integer value) {
        this.value = value;
    }
}
