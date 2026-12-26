package com.zzh.noteflow.note.biz.consumer;

import com.zzh.noteflow.note.biz.domain.dataobject.NoteLikeDO;
import com.zzh.noteflow.note.biz.model.dto.mq.LikeUnlikeNoteMqDTO;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LikeUnlikeNoteConsumer 核心逻辑单元测试：
 * 1. 批次内按 createTime 取最新，避免奇偶抵消导致终态反转；
 * 2. 按联合唯一键 (user_id, note_id) 升序排序，消除并发批量 upsert 死锁；
 * 3. Nacos 配置 DataId 动态拼装与限流阈值 YAML 解析。
 */
class LikeUnlikeNoteConsumerTest {

    @Test
    void mergeAndSortOperations_shouldKeepLatestStateByCreateTime_notCancelByParity() {
        LikeUnlikeNoteConsumer consumer = new LikeUnlikeNoteConsumer();
        LocalDateTime base = LocalDateTime.of(2026, 12, 26, 12, 0, 0);

        // 同一用户对同一笔记交替点赞/取消（偶数次 4 条，最后一次是点赞 status=1）
        // 若用旧版奇偶抵消会被清空或误留中间状态；按 createTime 取最新必须保留 status=1
        List<LikeUnlikeNoteMqDTO> batch = List.of(
                LikeUnlikeNoteMqDTO.builder().userId(101L).noteId(2001L).type(1).createTime(base.plusSeconds(1)).build(),
                LikeUnlikeNoteMqDTO.builder().userId(101L).noteId(2001L).type(0).createTime(base.plusSeconds(2)).build(),
                LikeUnlikeNoteMqDTO.builder().userId(101L).noteId(2001L).type(1).createTime(base.plusSeconds(4)).build(),
                LikeUnlikeNoteMqDTO.builder().userId(101L).noteId(2001L).type(0).createTime(base.plusSeconds(3)).build()
        );

        List<NoteLikeDO> result = consumer.mergeAndSortOperations(batch);

        assertEquals(1, result.size());
        assertEquals(101L, result.get(0).getUserId());
        assertEquals(2001L, result.get(0).getNoteId());
        assertEquals(1, result.get(0).getStatus());
        assertEquals(base.plusSeconds(4), result.get(0).getCreateTime());
    }

    @Test
    void mergeAndSortOperations_shouldSortByUserIdThenNoteId_toPreventDeadlock() {
        LikeUnlikeNoteConsumer consumer = new LikeUnlikeNoteConsumer();
        LocalDateTime now = LocalDateTime.of(2026, 12, 26, 12, 0, 0);

        List<LikeUnlikeNoteMqDTO> batch = List.of(
                LikeUnlikeNoteMqDTO.builder().userId(300L).noteId(50L).type(1).createTime(now).build(),
                LikeUnlikeNoteMqDTO.builder().userId(100L).noteId(90L).type(1).createTime(now).build(),
                LikeUnlikeNoteMqDTO.builder().userId(100L).noteId(20L).type(0).createTime(now).build(),
                LikeUnlikeNoteMqDTO.builder().userId(200L).noteId(10L).type(1).createTime(now).build()
        );

        List<NoteLikeDO> result = consumer.mergeAndSortOperations(batch);

        assertEquals(4, result.size());
        assertEquals(100L, result.get(0).getUserId());
        assertEquals(20L, result.get(0).getNoteId());
        assertEquals(100L, result.get(1).getUserId());
        assertEquals(90L, result.get(1).getNoteId());
        assertEquals(200L, result.get(2).getUserId());
        assertEquals(10L, result.get(2).getNoteId());
        assertEquals(300L, result.get(3).getUserId());
        assertEquals(50L, result.get(3).getNoteId());
    }

    @Test
    void resolveRateLimitConfigDataId_shouldFollowActiveProfileAndExtension() {
        LikeUnlikeNoteConsumer consumer = new LikeUnlikeNoteConsumer();
        ReflectionTestUtils.setField(consumer, "applicationName", "noteflow-note");
        ReflectionTestUtils.setField(consumer, "activeProfile", "prod,metrics");
        ReflectionTestUtils.setField(consumer, "configFileExtension", "yaml");

        assertEquals("noteflow-note-prod.yaml", consumer.resolveRateLimitConfigDataId());
    }

    @Test
    void parseRateLimit_shouldExtractConfiguredInteger() {
        LikeUnlikeNoteConsumer consumer = new LikeUnlikeNoteConsumer();
        String yaml = """
                noteflow:
                  note:
                    consumer:
                      rate-limit: 3200
                """;

        assertEquals(3200, consumer.parseRateLimit(yaml));
        assertNull(consumer.parseRateLimit("invalid: [yaml"));
    }
}
