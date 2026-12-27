package com.zzh.noteflow.note.biz.config;

import com.zzh.framework.biz.context.context.MdcTaskDecorator;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

@Configuration
public class ThreadPoolConfig {

    @Bean(name = "taskExecutor")
    public ThreadPoolTaskExecutor taskExecutor(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 核心线程数
        executor.setCorePoolSize(10);
        // 最大线程数
        executor.setMaxPoolSize(50);
        // 队列容量
        executor.setQueueCapacity(200);
        // 线程活跃时间（秒）
        executor.setKeepAliveSeconds(30);
        // 线程名前缀
        executor.setThreadNamePrefix("NoteExecutor-");
        // 透传 MDC / TraceId / 登录用户上下文到异步线程
        executor.setTaskDecorator(new MdcTaskDecorator());

        // 拒绝策略：由调用线程处理（一般为主线程）
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());

        // 等待所有任务结束后再关闭线程池
        executor.setWaitForTasksToCompleteOnShutdown(true);
        // 设置等待时间，如果超过这个时间还没有销毁就强制销毁，以确保应用最后能够被关闭，而不是被没有完成的任务阻塞
        executor.setAwaitTerminationSeconds(60);

        executor.initialize();
        bindThreadPoolMetrics(meterRegistryProvider.getIfAvailable(), "taskExecutor", executor);
        return executor;
    }

    /**
     * 笔记详情并行 RPC 专用线程池（IO 密集型）
     * 与通用异步线程池 taskExecutor 隔离，避免压测/高并发冷回源时与缓存回填、布隆初始化等旁路任务互相排队
     */
    @Bean(name = "noteDetailExecutor")
    public ThreadPoolTaskExecutor noteDetailExecutor(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 并行详情查询为典型 IO 密集型 RPC，调大核心线程数消除共享线程池(core=10)在高并发下的排队瓶颈
        executor.setCorePoolSize(32);
        executor.setMaxPoolSize(64);
        executor.setQueueCapacity(200);
        executor.setKeepAliveSeconds(30);
        executor.setThreadNamePrefix("NoteDetailExecutor-");
        executor.setTaskDecorator(new MdcTaskDecorator());
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        bindThreadPoolMetrics(meterRegistryProvider.getIfAvailable(), "noteDetailExecutor", executor);
        return executor;
    }

    /**
     * 注册线程池活跃线程数、当前池大小、队列积压与剩余容量指标到 Prometheus
     */
    static void bindThreadPoolMetrics(MeterRegistry registry, String poolName, ThreadPoolTaskExecutor executor) {
        if (registry == null || executor == null) {
            return;
        }
        Gauge.builder("noteflow_threadpool_active", executor, ThreadPoolTaskExecutor::getActiveCount)
                .tag("pool", poolName)
                .description("Active thread count of executor")
                .register(registry);
        Gauge.builder("noteflow_threadpool_pool_size", executor, ThreadPoolTaskExecutor::getPoolSize)
                .tag("pool", poolName)
                .description("Current thread pool size of executor")
                .register(registry);
        Gauge.builder("noteflow_threadpool_queue_size", executor,
                        e -> e.getThreadPoolExecutor().getQueue().size())
                .tag("pool", poolName)
                .description("Queued task count of executor")
                .register(registry);
        Gauge.builder("noteflow_threadpool_queue_remaining", executor,
                        e -> e.getThreadPoolExecutor().getQueue().remainingCapacity())
                .tag("pool", poolName)
                .description("Remaining queue capacity of executor")
                .register(registry);
    }
}
