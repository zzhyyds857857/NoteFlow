package com.zzh.xiaohashu.auth.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzh.xiaohashu.auth.domain.dataobject.RoleDO;
import com.zzh.xiaohashu.auth.domain.dataobject.UserDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface RoleDOMapper extends BaseMapper<UserDO> {
    /**
     * 查询所有被启用的角色
     *
     * @return
     */
    List<RoleDO> selectEnabledList();
}