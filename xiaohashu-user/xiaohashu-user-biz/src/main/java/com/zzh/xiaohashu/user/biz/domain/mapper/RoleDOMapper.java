package com.zzh.xiaohashu.user.biz.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import com.zzh.xiaohashu.user.biz.domain.dataobject.RoleDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface RoleDOMapper extends BaseMapper<RoleDO> {
    /**
     * 查询所有被启用的角色
     *
     * @return
     */
    List<RoleDO> selectEnabledList();

    RoleDO selectByPrimaryKey(Long id);
}