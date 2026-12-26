-- ============================================================
-- 增量迁移：为 t_mq_send_fail 补充重试次数、状态字段与联合索引
-- 用途：配合 MqRetryJob 实现毒丸消息重试上限熔断，避免坏消息永久阻塞扫描队列
-- ============================================================

USE `noteflow`;

ALTER TABLE `t_mq_send_fail`
    ADD COLUMN `retry_count` int NOT NULL DEFAULT 0 COMMENT '已重试次数' AFTER `body_json`,
    ADD COLUMN `status` tinyint NOT NULL DEFAULT 0 COMMENT '重试状态：0-待重试，2-超过最大重试次数（待人工介入）' AFTER `retry_count`,
    ADD COLUMN `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间' AFTER `create_time`,
    ADD KEY `idx_status_id` (`status`, `id`);
