package com.zzh.noteflow.count.biz.domain.mapper;

import com.zzh.noteflow.count.biz.domain.dataobject.UserCountDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * 用户计数表 Mapper 接口
 * </p>
 *
 * @author zzh
 * @since 2026-05-18
 */
public interface UserCountDOMapper extends BaseMapper<UserCountDO> {
    /**
     * 添加或更新粉丝总数
     * @param count
     * @param userId
     * @return
     */
    int insertOrUpdateFansTotalByUserId(@Param("count") Integer count, @Param("userId") Long userId);

    /**
     * 添加或更新关注总数
     * @param count
     * @param userId
     * @return
     */
    int insertOrUpdateFollowingTotalByUserId(@Param("count") Integer count, @Param("userId") Long userId);

    /**
     * 添加记录或更新笔记点赞数
     * @param count
     * @param userId
     * @return
     */
    int insertOrUpdateLikeTotalByUserId(@Param("count") Integer count, @Param("userId") Long userId);

    /**
     * 添加记录或更新笔记发布数
     * @param count
     * @param userId
     * @return
     */
    int insertOrUpdateNoteTotalByUserId(@Param("count") Long count, @Param("userId") Long userId);

    /**
     * 根据用户 ID 查询
     * @param userId
     * @return
     */
    UserCountDO selectByUserId(Long userId);

    /**
     * 根据用户 ID 集合批量查询
     * @param userIds
     * @return
     */
    List<UserCountDO> selectByUserIds(@Param("userIds") List<Long> userIds);
}
