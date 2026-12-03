package com.eco.bird.auth.api;

public record CaptchaChallengeResponse(
        String challengeId,
        String imageDataUrl,
        long expiresIn) {
}
