package com.zzh.xiaohashu.auth;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * @Description: 测试 ThreadPoolTaskExecutor
 * @Author: zzh
 * @Date: 2022/3/21 10:07
 */
@SpringBootTest
@Slf4j
public class ThreadPoolTaskExecutorTests {
    @Resource
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    /**
     * 测试线程池
     */
    @Test
    public void testSubmit(){
        threadPoolTaskExecutor.submit(() -> log.info("异步线程"));
    }
}
