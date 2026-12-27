-- ============================================================================
-- 存量 leaf 库迁移脚本：补充 leaf-segment-noteflow-id 号段标识
-- 解决新用户注册调用 leaf-segment-noteflow-id 时因库内仅存在旧键
-- leaf-segment-xiaohashu-id 导致的 500 报错，并继承既有 max_id 避免撞号。
-- ============================================================================

USE `leaf`;

INSERT INTO `leaf_alloc` (`biz_tag`, `max_id`, `step`, `description`)
SELECT
  'leaf-segment-noteflow-id',
  COALESCE(MAX(`max_id`), 10000),
  COALESCE(MAX(`step`), 2000),
  'NoteFlow 号 ID'
FROM `leaf_alloc`
WHERE `biz_tag` = 'leaf-segment-xiaohashu-id'
ON DUPLICATE KEY UPDATE
  `max_id` = GREATEST(`leaf_alloc`.`max_id`, VALUES(`max_id`)),
  `description` = VALUES(`description`);
