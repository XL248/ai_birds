package com.eco.bird.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class BirdChatRateLimiter {
    private static final int CLEANUP_THRESHOLD = 1000;

    private final int maxRequests;
    private final long windowNanos;
    private final long minimumIntervalNanos;
    private final ConcurrentHashMap<Integer, Window> windows = new ConcurrentHashMap<>();

    public BirdChatRateLimiter(
            @Value("${app.ai.chat-rate-max-requests:6}") int maxRequests,
            @Value("${app.ai.chat-rate-window-seconds:60}") int windowSeconds,
            @Value("${app.ai.chat-rate-min-interval-seconds:2}") int minimumIntervalSeconds) {
        this.maxRequests = Math.max(1, maxRequests);
        this.windowNanos = Duration.ofSeconds(Math.max(1, windowSeconds)).toNanos();
        this.minimumIntervalNanos = Duration.ofSeconds(
                Math.max(0, minimumIntervalSeconds)).toNanos();
    }

    public void acquire(Integer userId) {
        if (userId == null) {
            throw new IllegalArgumentException("缺少用户信息");
        }
        long now = System.nanoTime();
        Window window = windows.computeIfAbsent(userId, ignored -> new Window());
        long retryAfter;
        synchronized (window) {
            prune(window.requests, now);
            if (!window.requests.isEmpty()) {
                long sinceLast = now - window.requests.peekLast();
                if (sinceLast < minimumIntervalNanos) {
                    retryAfter = Math.max(1, minimumIntervalNanos - sinceLast);
                    throw limited(retryAfter);
                }
            }
            if (window.requests.size() >= maxRequests) {
                long expiresAt = window.requests.peekFirst() + windowNanos;
                retryAfter = Math.max(1, expiresAt - now);
                throw limited(retryAfter);
            }
            window.requests.addLast(now);
        }
        if (windows.size() > CLEANUP_THRESHOLD) {
            cleanup(now);
        }
    }

    private AiRateLimitException limited(long retryAfterNanos) {
        long seconds = Math.max(
                1, (long) Math.ceil(retryAfterNanos / 1_000_000_000.0));
        return new AiRateLimitException(
                "提问过于频繁，请在 " + seconds + " 秒后重试", seconds);
    }

    private void prune(Deque<Long> requests, long now) {
        while (!requests.isEmpty() && now - requests.peekFirst() >= windowNanos) {
            requests.removeFirst();
        }
    }

    private void cleanup(long now) {
        windows.entrySet().removeIf(entry -> {
            Window window = entry.getValue();
            synchronized (window) {
                prune(window.requests, now);
                return window.requests.isEmpty();
            }
        });
    }

    private static final class Window {
        private final Deque<Long> requests = new ArrayDeque<>();
    }
}
