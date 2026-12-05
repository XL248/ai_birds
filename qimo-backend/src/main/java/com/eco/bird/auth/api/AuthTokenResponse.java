package com.eco.bird.auth.api;

import com.eco.bird.auth.domain.AuthToken;

public record AuthTokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn) {

    public static AuthTokenResponse from(AuthToken token) {
        return new AuthTokenResponse(
                token.accessToken(),
                token.refreshToken(),
                token.tokenType(),
                token.expiresIn());
    }
}
