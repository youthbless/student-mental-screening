package com.sms.security;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class LoginRateLimiterTest {
    @Test
    void limitIsAtomicForConcurrentAttemptsAndIndependentPerAddress() throws Exception {
        String ip = "test-" + UUID.randomUUID();
        var pool = Executors.newFixedThreadPool(40);
        var start = new CountDownLatch(1);
        var accepted = new AtomicInteger();
        try {
            for (int i = 0; i < 40; i++) pool.submit(() -> {
                try {
                    start.await();
                    if (RateLimiter.tryAcquireLogin(ip)) accepted.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
            assertEquals(30, accepted.get());
            assertFalse(RateLimiter.tryAcquireLogin(ip));
            assertTrue(RateLimiter.tryAcquireLogin(ip + "-other"));
            assertFalse(RateLimiter.tryAcquireLogin(null));
        } finally {
            pool.shutdownNow();
        }
    }
}
