package com.zzh.framework.common.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

/**
 * @Description: JSON 工具类
 * @Author: zzh
 * @Date: 2022/1/20 16:05
 */
@Slf4j
public class JsonUtils {

    private static ObjectMapper OBJECT_MAPPER;

    /**
     * 初始化：由 Jackson Starter 自动配置类调用
     *
     * @param objectMapper
     */
    public static void init(ObjectMapper objectMapper) {
        OBJECT_MAPPER = objectMapper;
        log.info("JsonUtils initialized with Spring-managed ObjectMapper");
    }

    /**
     * 将对象转换为 JSON 字符串
     * @param obj
     * @return
     */
    public static String toJsonString(Object obj) {
        if (OBJECT_MAPPER == null) {
            throw new IllegalStateException("ObjectMapper not initialized. Make sure you have included xiaoha-spring-boot-starter-jackson dependency.");
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            log.error("JSON serialization failed, object: {}", obj, e);
            throw new RuntimeException("JSON serialization failed", e);
        }
    }

    /**
     * 将 JSON 字符串转换为指定类型的对象
     * @param json JSON字符串
     * @param clazz 目标类型
     * @return 转换后的对象
     */
    public static <T> T parseObject(String json, Class<T> clazz) {
        if (OBJECT_MAPPER == null) {
            throw new IllegalStateException("ObjectMapper not initialized. Make sure you have included xiaoha-spring-boot-starter-jackson dependency.");
        }
        try {
            return OBJECT_MAPPER.readValue(json, clazz);
        } catch (Exception e) {
            log.error("JSON deserialization failed, json: {}", json, e);
            throw new RuntimeException("JSON deserialization failed", e);
        }
    }

    /**
     * 获取 ObjectMapper 实例
     * @return ObjectMapper
     */
    public static ObjectMapper getObjectMapper() {
        if (OBJECT_MAPPER == null) {
            throw new IllegalStateException("ObjectMapper not initialized. Make sure you have included xiaoha-spring-boot-starter-jackson dependency.");
        }
        return OBJECT_MAPPER;
    }
}
