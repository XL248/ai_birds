package com.eco.bird.auth.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record EmailCodeRequest(
        @NotBlank(message = "请输入邮箱")
        @Email(message = "邮箱格式不正确")
        String email,
        @NotBlank(message = "请选择验证码用途")
        String purpose,
        @NotBlank(message = "请先完成图形验证码")
        String captchaChallengeId,
        @NotBlank(message = "请输入图形验证码")
        String captchaAnswer) {
}
