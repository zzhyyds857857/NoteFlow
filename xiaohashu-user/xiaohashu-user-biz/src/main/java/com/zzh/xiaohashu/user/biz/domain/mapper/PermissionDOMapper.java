package com.zzh.xiaohashu.user.biz.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import com.zzh.xiaohashu.user.biz.domain.dataobject.PermissionDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface PermissionDOMapper extends BaseMapper<PermissionDO> {
    /**
     * 查询 APP 端所有被启用的权限
     *
     * @return
     */
    List<PermissionDO> selectAppEnabledList();
}