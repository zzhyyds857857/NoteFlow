package com.zzh.xiaohashu.auth.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzh.xiaohashu.auth.domain.dataobject.PermissionDO;
import com.zzh.xiaohashu.auth.domain.dataobject.RolePermissionDO;
import com.zzh.xiaohashu.auth.domain.dataobject.UserDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RolePermissionDOMapper extends BaseMapper<RolePermissionDO> {
    /**
     * 根据角色 ID 列表查询权限列表
     *
     * @param roleIds
     * @return
     */
    List<RolePermissionDO>selectByRoleIds(@Param("roleIds") List<Long> roleIds);
}