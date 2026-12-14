-- LUA 脚本：批量从 Roaring Bitmap 获取笔记点赞状态
-- 与 bloom_batch_get_note_liked.lua 返回结构保持一致：
--   results[1] = -1 表示位图不存在（调用方需要回源初始化）
--   results[1] = 1  表示存在，后续依次是每篇笔记的点赞状态

local key = KEYS[1] -- 操作的 Roaring Bitmap Key

local results = {}

local exists = redis.call('EXISTS', key)
if exists == 0 then
    results[1] = -1
    return results
end

results[1] = 1

for i = 1, #ARGV do
    -- R64.GETBIT：1 表示已点赞，0 表示未点赞（位图无假阳性）
    results[i + 1] = redis.call('R64.GETBIT', key, ARGV[i])
end

return results
