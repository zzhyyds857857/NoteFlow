package com.zzh.framework.biz.context.context;

import com.alibaba.ttl.TransmittableThreadLocal;
import com.zzh.framework.common.constant.GlobalConstants;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * @Description: 登录用户上下文
 * @Author: zzh
 * @Date: 2022/3/21 10:09
 */
public class LoginUserContextHolder {
    // 初始化一个ThreadLocal变量 每个请求都在独立线程中执行
    //1.每个线程都有自己独立的用户上下文数据2。不同请求之间的用户信息不会相互干扰3.避免多线程并发访问时的数据安全问题
    private static final ThreadLocal<Map<String, Object>> LOGIN_USER_CONTEXT_THREAD_LOCAL
            //使用 static 确保整个应用中只有一个 ThreadLocal 实例
            //不同线程访问这个静态变量时，每个线程会有自己独立的副本
            = TransmittableThreadLocal.withInitial(HashMap::new);//Map<String, Object>结构方便地存储更多用户相关的上下文信息
    //withInitial：创建一个带有"初始值工厂"的 ThreadLocal
    //HashMap::new：这是一个方法引用，等价于 () -> new HashMap<>()
    //首次调用 get() 时：如果当前线程还没有值，会自动调用 HashMap::new 创建一个新 HashMap

    /**
     * 设置用户 ID
     *
     * @param value 用户 ID
     */
    public static void setUserId(Object value) {
        LOGIN_USER_CONTEXT_THREAD_LOCAL.get().put(GlobalConstants.USER_ID, value);
    }

    /**
     * 获取用户 ID
     *
     * @return 用户 ID，如果不存在则返回 null
     */
    public static Long getUserId() {
        Object value = LOGIN_USER_CONTEXT_THREAD_LOCAL.get().get(GlobalConstants.USER_ID);
        if (Objects.isNull(value)) {
            return null;
        }
        return Long.valueOf(value.toString());
    }

    /**
     * 删除 ThreadLocal
     */
    public static void remove() {
        LOGIN_USER_CONTEXT_THREAD_LOCAL.remove();
    }
}
