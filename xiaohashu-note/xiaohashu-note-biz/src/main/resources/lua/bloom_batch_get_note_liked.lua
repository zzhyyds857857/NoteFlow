-- LUA 脚本：批量从布隆过滤器获取笔记点赞状态

local key = KEYS[1] -- 操作的布隆过滤器 Key

-- 笔记是否被点赞结果
local results = {}

-- 使用 EXISTS 命令检查布隆过滤器是否存在
local exists = redis.call('EXISTS', key)
if exists == 0 then
    results[1] = -1  -- 标识布隆过滤器不存在
    return results
end

-- 第一个元素标识布隆过滤器存在（非 -1）
results[1] = 1

-- 循环获取笔记是否点赞
-- BF.EXISTS 返回值：1 表示可能存在（已点赞），0 表示一定不存在（未点赞）
for i = 1, #ARGV do
    results[i+1] = redis.call("BF.EXISTS", key, ARGV[i])
end

return results