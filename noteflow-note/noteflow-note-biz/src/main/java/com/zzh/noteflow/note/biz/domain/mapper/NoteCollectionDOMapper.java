package com.zzh.noteflow.note.biz.domain.mapper;

import com.zzh.noteflow.note.biz.domain.dataobject.NoteCollectionDO;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteCursorItemDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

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

    /**
     * 游标分页查询用户收藏的正常展示笔记列表（非笔记作者仅返回公开笔记）
     */
    List<NoteCursorItemDO> selectCollectedNoteListByUserIdAndCursor(@Param("userId") Long userId,
                                                                    @Param("cursor") Long cursor,
                                                                    @Param("loginUserId") Long loginUserId);
}
