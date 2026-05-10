package com.zzh.xiaohashu.user.biz.runner;

import cn.hutool.core.collection.CollUtil;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.xiaohashu.user.biz.constant.RedisKeyConstants;
import com.zzh.xiaohashu.user.biz.domain.dataobject.PermissionDO;
import com.zzh.xiaohashu.user.biz.domain.dataobject.RoleDO;
import com.zzh.xiaohashu.user.biz.domain.dataobject.RolePermissionDO;
import com.zzh.xiaohashu.user.biz.domain.mapper.PermissionDOMapper;
import com.zzh.xiaohashu.user.biz.domain.mapper.RoleDOMapper;
import com.zzh.xiaohashu.user.biz.domain.mapper.RolePermissionDOMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Component
@Slf4j
public class PushRolePermissions2RedisRunner implements ApplicationRunner {
    @Resource
    private RoleDOMapper roleDOMapper;
    @Resource
    private PermissionDOMapper permissionDOMapper;
    @Resource
    private RolePermissionDOMapper rolePermissionDOMapper;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    // 权限同步标记 Key
    private static final String PUSH_PERMISSION_FLAG = "push.permission.flag";

    /**
     * 启动时同步角色权限数据到 Redis 中
     */
    @Override
    public void run(ApplicationArguments args) {
        log.info("==> 服务启动，开始同步角色权限数据到 Redis 中...");

        try {
            //防重复执行机制（分布式锁思想）使用 Redis 的 SETNX
            // 是否能够同步数据: 原子操作，只有在键 PUSH_PERMISSION_FLAG 不存在时，才会设置该键的值为 "1"，并设置过期时间为 1 天
            Boolean canPushed = redisTemplate.opsForValue().setIfAbsent(PUSH_PERMISSION_FLAG, "1", 1, TimeUnit.DAYS);

            // 如果无法同步权限数据
            if(!canPushed){
                log.warn("==> 角色权限数据已经同步至 Redis 中，不再同步...");
                return;
            }

            // 查询出所有角色
            List<RoleDO> roleDOS = roleDOMapper.selectEnabledList();

            if (CollUtil.isNotEmpty(roleDOS)) {
                // 拿到所有角色的ID
                List<Long> roleIds = roleDOS.stream().map(RoleDO::getId).toList();//map遍历元素做转换

                // 根据角色 ID, 批量查询出所有角色对应的权限
                List<RolePermissionDO> rolePermissionDOS = rolePermissionDOMapper.selectByRoleIds(roleIds);
                // 按角色 ID 分组, 每个角色 ID 对应多个权限 ID（也是主键ID）
                Map<Long, List<Long>> roleIdPermissionIdsMap = rolePermissionDOS.stream().collect(
                        Collectors.groupingBy(RolePermissionDO::getRoleId,//groupingBy按指定key把 List 分成多组
                                Collectors.mapping(RolePermissionDO::getPermissionId, Collectors.toList()))//mapping分组之后，再对组内元素做转换
                );

                // 查询 APP 端所有被启用的权限
                List<PermissionDO> permissionDOS = permissionDOMapper.selectAppEnabledList();
                // 权限 ID - 权限 DO
                Map<Long, PermissionDO> permissionIdDOMap = permissionDOS.stream().collect(
                        Collectors.toMap(PermissionDO::getId, permissionDO -> permissionDO)//toMap List 直接转 Map，自己指定key和value
                );

                // 组织 角色ID-权限 关系
                Map<String, List<String>> roleIdPermissionDOMap = Maps.newHashMap();

                // 循环所有角色
                roleDOS.forEach(roleDO -> {
                    // 当前角色 ID
                    Long roleId = roleDO.getId();
                    // 当前角色 roleKey
                    String roleKey = roleDO.getRoleKey();//common_user
                    // 当前角色 ID 对应的权限 ID 集合
                    List<Long> permissionIds = roleIdPermissionIdsMap.get(roleId);
                    if (CollUtil.isNotEmpty(permissionIds)) {
                        List<String> permissionKeys = Lists.newArrayList();
                        permissionIds.forEach(permissionId -> {
                            // 根据权限 ID 获取具体的权限 DO 对象
                            PermissionDO permissionDO = permissionIdDOMap.get(permissionId);
                            permissionKeys.add(permissionDO.getPermissionKey());//["app:note:publish", "app:comment:publish"]
                        });
                        roleIdPermissionDOMap.put(roleKey, permissionKeys);
                    }
                });

                // 同步至 Redis 中，方便后续网关查询鉴权使用
                roleIdPermissionDOMap.forEach((roleKey, permissions) -> {
                    String key = RedisKeyConstants.buildRolePermissionsKey(roleKey);
                    redisTemplate.opsForValue().set(key, JsonUtils.toJsonString(permissions));
                    //role:permissions:common_user
                    //["app:note:publish", "app:comment:publish"]
                });
            }

            log.info("==> 服务启动，成功同步角色权限数据到 Redis 中...");
        } catch (Exception e) {
            log.error("==> 同步角色权限数据到 Redis 中失败: ", e);
        }

    }
}
//应用启动
//   ↓
//检查 Redis 防重标记 (SETNX)
//   ↓
//已存在？→ 是 → 跳过同步
//   ↓ 否
//查询所有启用角色
//   ↓
//批量查询角色-权限关联 → 按角色ID分组
//   ↓
//查询所有APP端启用权限 → 构建ID索引Map
//   ↓
//组装：角色ID → 完整权限对象列表
//   ↓
//逐个写入 Redis 缓存
//   ↓
//记录成功日志