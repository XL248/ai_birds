package com.eco.bird.auth.api;

import jakarta.validation.constraints.NotBlank;

public record RefreshTokenRequest(
        @NotBlank(message = "刷新令牌不能为空") String refreshToken) {
}
