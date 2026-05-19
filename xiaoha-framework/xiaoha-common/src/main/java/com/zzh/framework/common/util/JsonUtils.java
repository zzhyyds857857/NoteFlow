package com.zzh.framework.common.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.util.Map;

/**
 * @Description: JSON 工具类
 * @Author: zzh
 * @Date: 2022/1/20 16:05
 */
@Slf4j
public class JsonUtils {

    private static ObjectMapper OBJECT_MAPPER;//Spring 自带的 JSON 转换工具

    /**
     * 初始化：由 Jackson Starter 自动配置类调用
     *
     * @param objectMapper
     */
    public static void init(ObjectMapper objectMapper) {//Spring启动时自动把配置好的ObjectMapper传进来保证全局用同一个，配置统一
        OBJECT_MAPPER = objectMapper;
        log.info("JsonUtils initialized with Spring-managed ObjectMapper");
    }


    /**
     * 将对象转换为 JSON 字符串
     * @param obj
     * @return
     */
    public static String toJsonString(Object obj) {//把任何对象变成JSON字符串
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
     * @param jsonStr JSON字符串
     * @param clazz 目标类型
     * @return 转换后的对象
     */
    public static <T> T parseObject(String jsonStr, Class<T> clazz) {//把JSON转回Java对象
        if (OBJECT_MAPPER == null) {
            throw new IllegalStateException("ObjectMapper not initialized. Make sure you have included xiaoha-spring-boot-starter-jackson dependency.");
        }
        try {
            if (StringUtils.isBlank(jsonStr)) {
                return null;
            }
            return OBJECT_MAPPER.readValue(jsonStr, clazz);
        } catch (Exception e) {
            log.error("JSON deserialization failed, json: {}", jsonStr, e);
            throw new RuntimeException("JSON deserialization failed", e);
        }
    }

    public static <K, V> Map<K, V> parseMap(String jsonStr, Class<K> keyClass, Class<V> valueClass) throws Exception {
        // 创建 TypeReference，指定泛型类型 构造出带泛型的类型信息
        TypeReference<Map<K, V>> typeRef = new TypeReference<Map<K, V>>() {
        };

        // 将 JSON 字符串转换为 Map
        return OBJECT_MAPPER.readValue(jsonStr, OBJECT_MAPPER.getTypeFactory().constructMapType(Map.class, keyClass, valueClass));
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
