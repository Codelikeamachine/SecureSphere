package com.securesphere.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class AsyncScanConfigTest {
    @Test
    void appliesConfiguredWorkerPoolSizes() {
        AsyncScanConfig config = new AsyncScanConfig();
        ReflectionTestUtils.setField(config, "corePoolSize", 2);
        ReflectionTestUtils.setField(config, "maxPoolSize", 4);
        ReflectionTestUtils.setField(config, "queueCapacity", 8);

        ThreadPoolTaskExecutor executor = assertInstanceOf(ThreadPoolTaskExecutor.class, config.scanExecutor());
        try {
            assertEquals(2, executor.getCorePoolSize());
            assertEquals(4, executor.getMaxPoolSize());
            assertEquals(8, executor.getThreadPoolExecutor().getQueue().remainingCapacity());
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void clampsInvalidWorkerPoolSizesToSafeMinimums() {
        AsyncScanConfig config = new AsyncScanConfig();
        ReflectionTestUtils.setField(config, "corePoolSize", 0);
        ReflectionTestUtils.setField(config, "maxPoolSize", 0);
        ReflectionTestUtils.setField(config, "queueCapacity", -1);

        ThreadPoolTaskExecutor executor = assertInstanceOf(ThreadPoolTaskExecutor.class, config.scanExecutor());
        try {
            assertEquals(1, executor.getCorePoolSize());
            assertEquals(1, executor.getMaxPoolSize());
            assertEquals(0, executor.getThreadPoolExecutor().getQueue().remainingCapacity());
        } finally {
            executor.shutdown();
        }
    }
}
