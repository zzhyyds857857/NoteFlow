-- ============================================================================
-- NoteFlow Leaf 分布式 ID 号段库初始化脚本（独立库：leaf）
-- 对应服务：noteflow-distributed-id-generator-biz
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `leaf` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `leaf`;

CREATE TABLE IF NOT EXISTS `leaf_alloc` (
  `biz_tag` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '业务标识',
  `max_id` bigint NOT NULL DEFAULT '1' COMMENT '当前已分配最大 ID',
  `step` int NOT NULL COMMENT '每次号段步长',
  `description` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '业务描述',
  `update_time` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`biz_tag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Leaf 号段分配表';

INSERT INTO `leaf_alloc` (`biz_tag`, `max_id`, `step`, `description`)
VALUES
  ('leaf-segment-user-id', 1000, 2000, '用户 ID'),
  ('leaf-segment-noteflow-id', 10000, 2000, 'NoteFlow 号 ID'),
  ('leaf-segment-comment-id', 10000, 2000, '评论 ID')
ON DUPLICATE KEY UPDATE `description` = VALUES(`description`);
