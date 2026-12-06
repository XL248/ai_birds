package com.eco.bird.auth.api;

import jakarta.validation.constraints.NotBlank;

public record CaptchaChallengeRequest(
        @NotBlank(message = "请选择验证码用途") String purpose) {
}
