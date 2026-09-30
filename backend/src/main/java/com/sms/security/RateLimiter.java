package com.sms.security;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简易内存令牌桶限流器。
 * 针对聊天接口：每用户每分钟最多 20 次请求。
 * 针对注册接口：每 IP 每分钟最多 5 次请求。
 */
public final class RateLimiter {

    private static final int MAX_REQUESTS_PER_MINUTE = 20;
    private static final int MAX_REGISTER_PER_MINUTE = 5;

    // userId -> 最近一分钟的请求时间窗口
    private static final Map<Long, Window> windows = new ConcurrentHashMap<>();

    // IP -> 注册时间窗口
    private static final Map<String, Window> registerWindows = new ConcurrentHashMap<>();

    private RateLimiter() {
    }

    public static boolean tryAcquire(Long userId) {
        // null 安全检查：未登录用户放行（由拦截器保证不会到达此处）
        if (userId == null) {
            return true;
        }
        LocalDateTime now = LocalDateTime.now();
        windows.compute(userId, (id, w) -> {
            if (w == null || w.isExpired(now)) {
                return new Window(now);
            }
            w.increment();
            return w;
        });
        Window current = windows.get(userId);
        boolean allowed = current != null && current.getCount() <= MAX_REQUESTS_PER_MINUTE;
        cleanUpExpired();
        return allowed;
    }

    /**
     * 注册接口限流：每 IP 每分钟最多 5 次
     */
    public static boolean tryAcquireRegister(String ip) {
        // null 安全检查
        if (ip == null || ip.isEmpty()) {
            return true;
        }
        LocalDateTime now = LocalDateTime.now();
        registerWindows.compute(ip, (key, w) -> {
            if (w == null || w.isExpired(now)) {
                return new Window(now);
            }
            w.increment();
            return w;
        });
        Window current = registerWindows.get(ip);
        boolean allowed = current != null && current.getCount() <= MAX_REGISTER_PER_MINUTE;
        cleanUpRegisterExpired();
        return allowed;
    }

    private static void cleanUpExpired() {
        LocalDateTime now = LocalDateTime.now();
        windows.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
    }

    private static void cleanUpRegisterExpired() {
        LocalDateTime now = LocalDateTime.now();
        registerWindows.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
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
