-- 操作的 Key
local key = KEYS[1]

-- 定义一个空表（数组）装多个数据的容器 用来存放 ZADD 需要的参数
local zaddArgs = {}

-- 遍历 ARGV 参数，将分数和值按顺序插入到 zaddArgs 变量中
for i = 1, #ARGV - 1, 2 do -- 从第 1 个开始 结束位置 #取长度 步长为 2 每次跳 2 个
    table.insert(zaddArgs, ARGV[i])      -- 分数（关注时间）
    table.insert(zaddArgs, ARGV[i+1])    -- 值（关注的用户ID）
end

-- 调用 ZADD 批量插入数据
redis.call('ZADD', key, unpack(zaddArgs))-- unpack(zaddArgs)：把表展开成参数列表

-- 设置 ZSet 的过期时间
local expireTime = ARGV[#ARGV] -- 最后一个参数为过期时间
redis.call('EXPIRE', key, expireTime)

return 0
