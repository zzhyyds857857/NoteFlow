package com.zzh.noteflow.note.biz.domain.mapper;

import com.zzh.noteflow.note.biz.domain.dataobject.NoteDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * 笔记表 Mapper 接口
 * </p>
 *
 * @author zzh
 * @since 2026-05-12
 */
public interface NoteDOMapper extends BaseMapper<NoteDO> {
    /**
     * 查询个人主页已发布笔记列表
     * @param creatorId
     * @param cursor
     * @param includePrivate 是否包含仅自己可见的私密笔记（仅作者本人查询时为 true）
     * @return
     */
    List<NoteDO> selectPublishedNoteListByUserIdAndCursor(@Param("creatorId") Long creatorId,
                                                          @Param("cursor") Long cursor,
                                                          @Param("includePrivate") boolean includePrivate);

}
