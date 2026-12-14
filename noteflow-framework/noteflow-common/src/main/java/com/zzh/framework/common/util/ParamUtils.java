package com.zzh.framework.common.util;

import java.util.regex.Pattern;

public class ParamUtils {
    private ParamUtils() {//new 对象必须调用构造函数 private构造函数外部无法访问无法 new 对象
    }

    // ============================== 校验昵称 ==============================
    // 定义昵称长度范围
    private static final int NICK_NAME_MIN_LENGTH = 2;
    private static final int NICK_NAME_MAX_LENGTH = 24;

    // 定义特殊字符的正则表达式
    private static final String NICK_NAME_REGEX = "[!@#$%^&*(),.?\":{}|<>]";
    private static final Pattern NICK_NAME_PATTERN = Pattern.compile(NICK_NAME_REGEX);//compile()编译正则 提升性能，避免重复编译

    /**
     * 昵称校验
     * - 长度：2-24 字符
     * - 不允许特殊字符
     *
     * @param nickname 昵称
     * @return 是否合法
     */
    public static boolean checkNickname(String nickname) {
        if (nickname == null) {
            return false;
        }
        // 检查长度
        if (nickname.length() < NICK_NAME_MIN_LENGTH || nickname.length() > NICK_NAME_MAX_LENGTH) {
            return false;
        }

        // 检查是否含有特殊字符
        return !NICK_NAME_PATTERN.matcher(nickname).find();//matcher()创建匹配器 → find()/matches() 执行匹配
    }

    // ============================== 校验NoteFlow号 ==============================
    // 定义 ID 长度范围
    private static final int ID_MIN_LENGTH = 6;
    private static final int ID_MAX_LENGTH = 15;

    // 定义正则表达式
    private static final String ID_REGEX = "^[a-zA-Z0-9_]+$";
    private static final Pattern ID_PATTERN = Pattern.compile(ID_REGEX);

    /**
     * NoteFlow ID 校验
     * - 长度：6-15 字符
     * - 仅允许字母、数字、下划线
     *
     * @param noteflowId NoteFlow号
     * @return 是否合法
     */
    public static boolean checkNoteflowId(String noteflowId) {
        if (noteflowId == null) {
            return false;
        }
        // 检查长度
        if (noteflowId.length() < ID_MIN_LENGTH || noteflowId.length() > ID_MAX_LENGTH) {
            return false;
        }
        // 检查格式
        return ID_PATTERN.matcher(noteflowId).matches();
    }

    // ============================== 通用长度校验 ==============================
    /**
     * 字符串长度校验
     *
     * @param str    待校验字符串
     * @param length 最大长度
     * @return 是否合法
     */
    public static boolean checkLength(String str, int length) {
        // 检查长度
        if (str.isEmpty() || str.length() > length) {
            return false;
        }
        return true;
    }
}
