package com.zzh.xiaohashu.count.biz.domain.mapper;

import com.zzh.xiaohashu.count.biz.domain.dataobject.CommentDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * 评论表 Mapper 接口
 * </p>
 *
 * @author zzh
 * @since 2026-05-29
 */
public interface CommentDOMapper extends BaseMapper<CommentDO> {
    /**
     * 更新一级评论的子评论总数
     * @param parentId
     * @param count
     * @return
     */
    int updateChildCommentTotal(@Param("parentId") Long parentId, @Param("count") int count);

    /**
     * 更新评论点赞数
     * @param count
     * @param commentId
     * @return
     */
    int updateLikeTotalByCommentId(@Param("count") Integer count,
                                   @Param("commentId") Long commentId);
}
