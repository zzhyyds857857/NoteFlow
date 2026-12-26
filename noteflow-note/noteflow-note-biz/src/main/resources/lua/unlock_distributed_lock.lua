-- 分布式锁安全释放脚本：仅当锁的持有者令牌一致时才删除，防止误删其他线程持有的锁
if redis.call('GET', KEYS[1]) == ARGV[1] then
    return redis.call('DEL', KEYS[1])
else
    return 0
end
