package com.zzh.framework.common.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.CollectionType;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Set;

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
            throw new IllegalStateException("ObjectMapper not initialized. Make sure you have included noteflow-spring-boot-starter-jackson dependency.");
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
            throw new IllegalStateException("ObjectMapper not initialized. Make sure you have included noteflow-spring-boot-starter-jackson dependency.");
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

    /**
     * 将 JSON 字符串解析为指定类型的 List 对象
     *
     * @param jsonStr
     * @param clazz
     * @return
     * @param <T>
     * @throws Exception
     */
    public static <T> List<T> parseList(String jsonStr, Class<T> clazz) throws Exception {
        // 使用 TypeReference 指定 List<T> 的泛型类型
        return OBJECT_MAPPER.readValue(jsonStr, new TypeReference<List<T>>() {
            @Override
            public CollectionType getType() {
                return OBJECT_MAPPER.getTypeFactory().constructCollectionType(List.class, clazz);
            }
        });
    }

    public static <K, V> Map<K, V> parseMap(String jsonStr, Class<K> keyClass, Class<V> valueClass) throws Exception {
        // 创建 TypeReference，指定泛型类型 构造出带泛型的类型信息
        TypeReference<Map<K, V>> typeRef = new TypeReference<Map<K, V>>() {
        };

        // 将 JSON 字符串转换为 Map
        return OBJECT_MAPPER.readValue(jsonStr, OBJECT_MAPPER.getTypeFactory().constructMapType(Map.class, keyClass, valueClass));
    }

    /**
     * 将 JSON 字符串解析为指定类型的 Set 对象
     *
     * @param jsonStr
     * @param clazz
     * @return
     * @param <T>
     * @throws Exception
     */
    public static <T> Set<T> parseSet(String jsonStr, Class<T> clazz) throws Exception {
        // 使用 TypeReference 指定 Set<T> 的泛型类型
        // 把 JSON 字符串 反序列化为 Java 对象
        return OBJECT_MAPPER.readValue(jsonStr, new TypeReference<>() {//解决 Java 泛型擦除，让 Jackson 知道要转成什么泛型类型

            @Override
            public CollectionType getType() {//动态构建「Set<具体类型>」
                return OBJECT_MAPPER.getTypeFactory()
                        //类型工厂：构建集合类型 = Set.class + 元素类型 clazz
                        .constructCollectionType(Set.class, clazz);
            }
        });
    }

    /**
     * 获取 ObjectMapper 实例
     * @return ObjectMapper
     */
    public static ObjectMapper getObjectMapper() {
        if (OBJECT_MAPPER == null) {
            throw new IllegalStateException("ObjectMapper not initialized. Make sure you have included noteflow-spring-boot-starter-jackson dependency.");
        }
        return OBJECT_MAPPER;
    }
}
