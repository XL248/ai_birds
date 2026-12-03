package com.eco.bird.auth.api;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "请选择登录方式") String loginType,
        String username,
        String password,
        String email,
        String emailCode,
        String captchaChallengeId,
        String captchaAnswer) {
}
