package com.zzh.noteflow.note.biz.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * @Description: 笔记可见范围枚举
 * @Author: zzh
 * @Date: 2022/5/12 10:09
 */
@Getter
@AllArgsConstructor
public enum NoteVisibleEnum {

    PUBLIC(0), // 公开，所有人可见
    PRIVATE(1); // 仅自己可见

    private final Integer code;

    public static NoteVisibleEnum valueOf(Integer code) {
        if (Objects.isNull(code)) {
            return null;
        }
        for (NoteVisibleEnum value : values()) {
            if (Objects.equals(value.getCode(), code)) {
                return value;
            }
        }
        return null;
    }

}
