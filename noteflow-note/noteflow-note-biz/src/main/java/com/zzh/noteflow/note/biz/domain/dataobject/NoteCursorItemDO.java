package com.zzh.noteflow.note.biz.domain.dataobject;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 游标分页查询投影 DO（用于收藏/赞过列表：携带关系表自增主键 cursorId 与笔记核心展示字段）
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class NoteCursorItemDO {

    /** 关系表自增主键 ID（t_note_collection.id / t_note_like.id），用作单调递减游标 */
    private Long cursorId;

    private Long id;

    private String title;

    private Long creatorId;

    private Boolean isTop;

    private Integer type;

    private String imgUris;

    private String videoUri;

    private Integer visible;
}
