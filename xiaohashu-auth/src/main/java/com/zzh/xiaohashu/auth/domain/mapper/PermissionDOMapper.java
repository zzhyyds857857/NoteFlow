package com.zzh.xiaohashu.auth.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzh.xiaohashu.auth.domain.dataobject.PermissionDO;
import com.zzh.xiaohashu.auth.domain.dataobject.UserDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PermissionDOMapper extends BaseMapper<UserDO> {

}