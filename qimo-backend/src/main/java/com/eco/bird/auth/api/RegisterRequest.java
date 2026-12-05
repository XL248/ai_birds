package com.eco.bird.auth.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "请输入用户名")
        @Size(min = 2, max = 32, message = "用户名需为2-32个字符")
        String username,
        @NotBlank(message = "请输入密码")
        @Size(min = 6, max = 64, message = "密码需为6-64个字符")
        String password,
        @NotBlank(message = "请输入邮箱")
        @Email(message = "邮箱格式不正确")
        String email,
        @NotBlank(message = "请输入邮箱验证码")
        String emailCode) {
}
