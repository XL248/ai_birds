package com.eco.bird.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BirdChatRateLimiterTest {
    @Test
    void rejectsRequestsOverWindowLimit() {
        BirdChatRateLimiter limiter = new BirdChatRateLimiter(2, 60, 0);

        assertDoesNotThrow(() -> limiter.acquire(7));
        assertDoesNotThrow(() -> limiter.acquire(7));
        AiRateLimitException exception = assertThrows(
                AiRateLimitException.class,
                () -> limiter.acquire(7));

        assertEquals(true, exception.retryAfterSeconds() >= 1);
    }

    @Test
    void appliesMinimumIntervalPerUser() {
        BirdChatRateLimiter limiter = new BirdChatRateLimiter(10, 60, 2);

        assertDoesNotThrow(() -> limiter.acquire(11));
        AiRateLimitException exception = assertThrows(
                AiRateLimitException.class,
                () -> limiter.acquire(11));

        assertEquals(true, exception.retryAfterSeconds() >= 1);
        assertDoesNotThrow(() -> limiter.acquire(12));
    }
}
