package com.zzh.xiaohashu.auth;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;

@SpringBootTest
@Slf4j
public class RedisTests {
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * 测试 RedisTemplate
     */
    @Test
    public void testSetKeyValue() {
        redisTemplate.opsForValue().set("name", "张三");
    }

    @Test
    public void testHasKey(){
        log.info("key 是否存在：{}",Boolean.TRUE.equals(redisTemplate.hasKey("name")));
    }

    @Test
    public void testGetValue(){
        log.info("value 值：{}", redisTemplate.opsForValue().get("name"));
    }

    @Test
    public void testDeleteKey(){
        log.info("删除结果：{}", redisTemplate.delete("name"));
    }
}
