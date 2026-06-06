package com.zzh.xiaohashu.count.biz.domain.mapper;

import com.zzh.xiaohashu.count.biz.domain.dataobject.NoteCountDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * 笔记计数表 Mapper 接口
 * </p>
 *
 * @author zzh
 * @since 2026-05-18
 */
public interface NoteCountDOMapper extends BaseMapper<NoteCountDO> {
    /**
     * 添加笔记计数记录或更新笔记点赞数
     * @param count
     * @param noteId
     * @return
     */
    int insertOrUpdateLikeTotalByNoteId(@Param("count") Integer count, @Param("noteId") Long noteId);

    /**
     * 添加记录或更新笔记收藏数
     * @param count
     * @param noteId
     * @return
     */
    int insertOrUpdateCollectTotalByNoteId(@Param("count") Integer count, @Param("noteId") Long noteId);

    /**
     * 添加记录或更新笔记评论数
     * @param count
     * @param noteId
     * @return
     */
    int insertOrUpdateCommentTotalByNoteId(@Param("count") int count, @Param("noteId") Long noteId);

    /**
     * 根据笔记 ID 批量查询
     * @param noteIds
     * @return
     */
    List<NoteCountDO> selectByNoteIds(@Param("noteIds") List<Long> noteIds);
}
