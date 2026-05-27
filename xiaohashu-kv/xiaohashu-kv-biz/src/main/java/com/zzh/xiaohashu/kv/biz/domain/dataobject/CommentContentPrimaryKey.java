package com.zzh.xiaohashu.kv.biz.domain.dataobject;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.cassandra.core.cql.PrimaryKeyType;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyClass;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyColumn;

import java.util.UUID;

/**
 * @author zzh
 * @description: 评论内容主键
 * @date 2026/5/27 16:05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@PrimaryKeyClass//这个类是整张表的主键
public class CommentContentPrimaryKey {

    @PrimaryKeyColumn(name = "note_id", type = PrimaryKeyType.PARTITIONED)//分区键 存在哪个节点的哪个分区
    private Long noteId; // 分区键1

    @PrimaryKeyColumn(name = "year_month", type = PrimaryKeyType.PARTITIONED)//分区 = 相同分区键的所有行
    private String yearMonth; // 分区键2

    @PrimaryKeyColumn(name = "content_id", type = PrimaryKeyType.CLUSTERED)//聚簇键 同一个分区里，数据按它排序
    private UUID contentId; // 聚簇键
}
