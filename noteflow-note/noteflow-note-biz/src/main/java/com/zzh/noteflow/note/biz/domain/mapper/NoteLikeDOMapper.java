package com.zzh.noteflow.note.biz.domain.mapper;

import com.zzh.noteflow.note.biz.domain.dataobject.NoteCursorItemDO;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteLikeDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * 笔记点赞表 Mapper 接口
 * </p>
 *
 * @author zzh
 * @since 2026-05-18
 */
public interface NoteLikeDOMapper extends BaseMapper<NoteLikeDO> {
    /**
     * 查询用户点赞的笔记列表
     * @param userId
     * @param limit
     * @return
     */
    List<NoteLikeDO> selectLikedByUserIdAndLimit(@Param("userId") Long userId, @Param("limit")  int limit);

    /**
     * 新增笔记点赞记录，若已存在，则更新笔记点赞记录
     * @param noteLikeDO
     * @return
     */
    int insertOrUpdate(NoteLikeDO noteLikeDO);

    /**
     * 批量插入或更新
     * @param noteLikeDOS
     * @return
     */
    int batchInsertOrUpdate(@Param("noteLikeDOS") List<NoteLikeDO> noteLikeDOS);

    /**
     * 查询某用户，对于一批量笔记的已点赞记录
     * @param userId
     * @param noteIds
     * @return
     */
    List<NoteLikeDO> selectByUserIdAndNoteIds(@Param("userId") Long userId,
                                              @Param("noteIds") List<Long> noteIds);

    /**
     * 游标分页查询用户赞过的正常展示笔记列表（非笔记作者仅返回公开笔记）
     */
    List<NoteCursorItemDO> selectLikedNoteListByUserIdAndCursor(@Param("userId") Long userId,
                                                                @Param("cursor") Long cursor,
                                                                @Param("loginUserId") Long loginUserId);
}
