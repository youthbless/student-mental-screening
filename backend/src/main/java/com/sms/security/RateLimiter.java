package com.sms.security;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简易内存令牌桶限流器。
 * 针对聊天接口：每用户每分钟最多 20 次请求。
 */
public final class RateLimiter {

    private static final int MAX_REQUESTS_PER_MINUTE = 20;

    // userId -> 最近一分钟的请求时间队列（用计数代替）
    private static final Map<Long, Window> windows = new ConcurrentHashMap<>();

    private RateLimiter() {
    }

    public static boolean tryAcquire(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        windows.compute(userId, (id, w) -> {
            if (w == null || w.isExpired(now)) {
                return new Window(now);
            }
            w.increment();
            return w;
        });
        Window current = windows.get(userId);
        return current != null && current.getCount() <= MAX_REQUESTS_PER_MINUTE;
    }

    private static class Window {
        private final LocalDateTime startTime;
        private int count;

        Window(LocalDateTime startTime) {
            this.startTime = startTime;
            this.count = 1;
        }

        boolean isExpired(LocalDateTime now) {
            return startTime.plusMinutes(1).isBefore(now);
        }

        void increment() {
            count++;
        }

        int getCount() {
            return count;
        }
    }
}
