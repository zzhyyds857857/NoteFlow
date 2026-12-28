-- 为个人主页「收藏 / 赞过」游标分页查询补齐联合索引 (user_id, status, id)
-- 作用：命中 user_id + status 等值过滤，并沿索引顺序倒序扫描 id < cursor，避免全表回表与 filesort。
USE `noteflow`;

ALTER TABLE `t_note_collection`
    ADD INDEX `idx_user_status_id` (`user_id`, `status`, `id`) USING BTREE;

ALTER TABLE `t_note_like`
    ADD INDEX `idx_user_status_id` (`user_id`, `status`, `id`) USING BTREE;
