package com.eco.bird.auth.api;

public record EmailCodeResponse(
        long expiresIn,
        long retryAfterSeconds) {
}
