-- 操作的 Key
local key = KEYS[1]
local noteId = ARGV[1] -- 笔记ID
local expireSeconds = ARGV[2] -- 过期时间（秒）

-- 首次创建时显式指定容量与误判率：
-- 不指定的话 BF.ADD 会按默认容量 100 创建，之后按 2 倍自动扩容，
-- 多个子过滤器叠加后误判率会明显高于 1%（实测 1000 项时约 0.9%）。
if redis.call('EXISTS', key) == 0 then
    redis.call('BF.RESERVE', key, 0.01, 1000)
end

redis.call("BF.ADD", key, noteId)
-- 设置过期时间
redis.call("EXPIRE", key, expireSeconds)
return 0
