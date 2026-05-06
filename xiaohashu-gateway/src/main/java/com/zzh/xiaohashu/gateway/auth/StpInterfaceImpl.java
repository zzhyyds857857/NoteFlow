package com.zzh.xiaohashu.gateway.auth;

import cn.dev33.satoken.stp.StpInterface;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zzh.xiaohashu.gateway.constant.RedisKeyConstants;
import jakarta.annotation.Resource;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * @Description: 自定义权限验证接口扩展
 * @Author: zzh
 * @Date: 2022/3/21 10:09
 */
@Slf4j
@Component
public class StpInterfaceImpl implements StpInterface {
    @Resource
    private RedisTemplate<String, String> redisTemplate;
    @Resource
    private ObjectMapper objectMapper;
    @SneakyThrows
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        log.info("## 获取用户权限列表, loginId: {}", loginId);
        // 构建 用户-角色 Redis Key
        String userRoleKey = RedisKeyConstants.buildUserRoleKey(Long.valueOf(loginId.toString()));
        // 根据用户ID ，从 Redis 中获取该用户的角色集合
        String useRolesValue = redisTemplate.opsForValue().get(userRoleKey);
        // useRolesValue = "["common_user"]"
        if(StrUtil.isBlank(useRolesValue)){
            return null;
        }
        // 将 JSON 字符串转换为 List<String> 集合
        List<String> userRoleKeys = objectMapper.readValue(useRolesValue, new TypeReference<>() {});

        if(CollUtil.isNotEmpty(userRoleKeys)){
            // 查询这些角色对应的权限
            // 构建 角色-权限 Redis Key 集合
            List<String> rolePermissionsKeys = userRoleKeys.stream().map(RedisKeyConstants::buildRolePermissionsKey).toList();

            // 通过 key 集合批量查询权限，提升查询性能。
            List<String> rolePermissionsValues = redisTemplate.opsForValue().multiGet(rolePermissionsKeys);

            if(CollUtil.isNotEmpty(rolePermissionsValues)){
                List<String> permissions=new ArrayList<>();

                // 遍历所有角色的权限集合，统一添加到 permissions 集合中
                rolePermissionsValues.forEach(
                        jsonValue->{//jsonValue是Lambda参数的名称实际类型是String
                            try {
                                // 将 JSON 字符串转换为 List<String> 权限集合
                                List<String> rolePermissions = objectMapper.readValue(jsonValue, new TypeReference<>() {});
                                permissions.addAll(rolePermissions);
                            } catch (JsonProcessingException e) {
                                log.error("==> JSON 解析错误: ", e);
                            }
                        });
                // 返回此用户所拥有的权限
                return permissions;
            }
        }
        return null;
    }



    @SneakyThrows
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        log.info("## 获取用户角色列表, loginId: {}", loginId);
        // 构建 用户-角色 Redis Key
        String userRoleKey = RedisKeyConstants.buildUserRoleKey(Long.parseLong(loginId.toString()));
        // 根据用户 ID ，从 Redis 中获取该用户的角色集合
        String useRolesValue = redisTemplate.opsForValue().get(userRoleKey);
        // useRolesValue = "["common_user"]"
        if(StrUtil.isBlank(useRolesValue)){
            return null;
        }
        // 将 JSON 字符串转换为 List<String> 集合
        return objectMapper.readValue(useRolesValue, new TypeReference<>() {});
        // TypeReference 因为 Java 有类型擦除机制，泛型信息在运行时会被擦除。泛型在编译期做类型校验，运行时全部擦除
        //明确告诉 Jackson：我要的是 List<String>
        // {} 创建一个 TypeReference 的匿名子类
        //Jackson 通过反射获取这个子类的泛型类型信息
        //从而知道要转换成 List<String> 而不是 List<Object>
        // <> 自动推断为 List<String>
    }
}
