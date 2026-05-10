package com.zzh.xiaohashu.user.biz.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzh.xiaohashu.user.biz.domain.dataobject.UserDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserDOMapper extends BaseMapper<UserDO> {

    UserDO selectByPhone(String phone);
}
