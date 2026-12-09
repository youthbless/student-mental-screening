package com.sms.security;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 简易进程内固定窗口限流器。
 * 针对聊天接口：每用户每分钟最多 20 次请求。
 * 针对注册接口：每 IP 每分钟最多 5 次请求。
 * 针对登录接口：每直接连接地址每分钟最多 30 次请求。
 */
public final class RateLimiter {

    private static final int MAX_REQUESTS_PER_MINUTE = 20;
    private static final int MAX_REGISTER_PER_MINUTE = 5;
    private static final int MAX_LOGIN_PER_MINUTE = 30;

    // userId -> 最近一分钟的请求时间窗口
    private static final Map<Long, Window> windows = new ConcurrentHashMap<>();
    private static final Map<Long, Window> knowledgeWindows = new ConcurrentHashMap<>();

    // IP -> 注册时间窗口
    private static final Map<String, Window> registerWindows = new ConcurrentHashMap<>();
    private static final Map<String, Window> loginWindows = new ConcurrentHashMap<>();

    private RateLimiter() {
    }

    public static boolean tryAcquire(Long userId) {
        // null 安全检查：未登录用户放行（由拦截器保证不会到达此处）
        if (userId == null) {
            return true;
        }
        LocalDateTime now = LocalDateTime.now();
        AtomicBoolean allowed = new AtomicBoolean();
        windows.compute(userId, (id, w) -> {
            if (w == null || w.isExpired(now)) {
                w = new Window(now);
            } else {
                w.increment();
            }
            allowed.set(w.getCount() <= MAX_REQUESTS_PER_MINUTE);
            return w;
        });
        cleanUpExpired();
        return allowed.get();
    }

    /** 知识问答使用独立额度，避免与陪伴聊天互相占用。 */
    public static boolean tryAcquireKnowledge(Long userId) {
        if (userId == null) return false;
        LocalDateTime now = LocalDateTime.now();
        AtomicBoolean allowed = new AtomicBoolean();
        knowledgeWindows.compute(userId, (id, window) -> {
            if (window == null || window.isExpired(now)) window = new Window(now);
            else window.increment();
            allowed.set(window.getCount() <= MAX_REQUESTS_PER_MINUTE);
            return window;
        });
        knowledgeWindows.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
        return allowed.get();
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

    /** 登录按连接地址限制全部尝试，原子计数，避免并发请求超出额度。 */
    public static boolean tryAcquireLogin(String ip) {
        if (ip == null || ip.isBlank()) return false;
        LocalDateTime now = LocalDateTime.now();
        AtomicBoolean allowed = new AtomicBoolean();
        loginWindows.compute(ip, (key, window) -> {
            if (window == null || window.isExpired(now)) window = new Window(now);
            else window.increment();
            allowed.set(window.getCount() <= MAX_LOGIN_PER_MINUTE);
            return window;
        });
        loginWindows.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
        return allowed.get();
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
