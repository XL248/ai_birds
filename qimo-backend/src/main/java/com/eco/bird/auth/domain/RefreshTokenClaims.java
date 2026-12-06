package com.eco.bird.auth.domain;

import java.time.Instant;

public record RefreshTokenClaims(
        Integer userId,
        String sessionId,
        Instant expiresAt) {
}
