package com.zzh.xiaohashu.auth.domain.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzh.xiaohashu.auth.domain.dataobject.UserDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserDOMapper extends BaseMapper<UserDO> {

    /**
     * 根据手机号查询记录
     * @param phone 手机号
     * @return 用户信息
     */
    UserDO selectByPhone(@Param("phone") String phone);

}