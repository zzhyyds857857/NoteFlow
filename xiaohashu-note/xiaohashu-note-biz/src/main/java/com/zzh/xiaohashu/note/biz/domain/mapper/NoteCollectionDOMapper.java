package com.zzh.xiaohashu.note.biz.domain.mapper;

import com.zzh.xiaohashu.note.biz.domain.dataobject.NoteCollectionDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 * 笔记收藏表 Mapper 接口
 * </p>
 *
 * @author zzh
 * @since 2026-05-18
 */
public interface NoteCollectionDOMapper extends BaseMapper<NoteCollectionDO> {
    /**
     * 新增笔记收藏记录，若已存在，则更新笔记收藏记录
     * @param noteCollectionDO
     * @return
     */
    int insertOrUpdate(NoteCollectionDO noteCollectionDO);
}
