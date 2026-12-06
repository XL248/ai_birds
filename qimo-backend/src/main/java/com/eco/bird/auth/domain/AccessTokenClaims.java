package com.eco.bird.auth.domain;

import java.time.Instant;

public record AccessTokenClaims(
        Integer userId,
        String username,
        String sessionId,
        Instant expiresAt) {
}
