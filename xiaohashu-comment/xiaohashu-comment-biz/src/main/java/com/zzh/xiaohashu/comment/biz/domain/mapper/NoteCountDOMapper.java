package com.zzh.xiaohashu.comment.biz.domain.mapper;

import com.zzh.xiaohashu.comment.biz.domain.dataobject.NoteCountDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 * 笔记计数表 Mapper 接口
 * </p>
 *
 * @author zzh
 * @since 2026-05-30
 */
public interface NoteCountDOMapper extends BaseMapper<NoteCountDO> {
    /**
     * 查询笔记评论总数
     * @param noteId
     * @return
     */
    Long selectCommentTotalByNoteId(Long noteId);
}
