package com.eco.bird.auth.domain;

import java.time.Instant;

public record AuthToken(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        Integer userId,
        String sessionId,
        Instant refreshExpiresAt) {
}
