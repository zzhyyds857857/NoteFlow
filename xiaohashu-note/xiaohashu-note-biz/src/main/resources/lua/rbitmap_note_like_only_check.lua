-- LUA 脚本：从 Roaring Bitmap 校验单篇笔记是否已点赞
-- 返回 -1 表示位图不存在，1 表示已点赞，0 表示未点赞

local key = KEYS[1] -- 操作的 Roaring Bitmap Key
local noteId = ARGV[1] -- 笔记ID

local exists = redis.call('EXISTS', key)
if exists == 0 then
    return -1
end

return redis.call('R64.GETBIT', key, noteId)
