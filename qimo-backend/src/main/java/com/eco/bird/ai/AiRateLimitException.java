package com.eco.bird.ai;

public class AiRateLimitException extends RuntimeException {
    private final long retryAfterSeconds;

    public AiRateLimitException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
