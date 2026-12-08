package com.enterprisesupport.knowledge.infrastructure.config;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ThreadPoolConfig {
    @Bean(destroyMethod = "shutdown")
    public ThreadPoolExecutor auditLogExecutor() { return executor(2, 4, 256, "audit-log-"); }

    @Bean(destroyMethod = "shutdown")
    public ThreadPoolExecutor ragAsyncExecutor() { return executor(4, 8, 128, "rag-async-"); }

    private ThreadPoolExecutor executor(int core, int max, int capacity, String prefix) {
        AtomicInteger sequence = new AtomicInteger();
        ThreadFactory factory = task -> {
            Thread thread = new Thread(task, prefix + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        return new ThreadPoolExecutor(core, max, 60, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(capacity), factory, new ThreadPoolExecutor.CallerRunsPolicy());
    }
}
