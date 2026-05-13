package com.zzh.xiaohashu.note.biz.domain.mapper;

import com.zzh.xiaohashu.note.biz.domain.dataobject.TopicDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 * 话题表 Mapper 接口
 * </p>
 *
 * @author zzh
 * @since 2026-05-12
 */
public interface TopicDOMapper extends BaseMapper<TopicDO> {
    /**
     * 根据话题 ID 查询话题名称
     *
     * @param topicId
     * @return
     */
    String selectNameByPrimaryKey(Long topicId);
}
