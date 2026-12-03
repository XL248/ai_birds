package com.eco.bird.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(
        Jwt jwt,
        EmailCode emailCode,
        Captcha captcha,
        RateLimit rateLimit) {

    public record Jwt(
            String secret,
            String issuer,
            Duration accessTtl,
            Duration refreshTtl) {
    }

    public record EmailCode(
            Duration ttl,
            Duration retryAfter,
            String from) {
    }

    public record Captcha(
            Duration challengeTtl,
            int maxLoginFailures,
            Duration failureWindow) {
    }

    public record RateLimit(
            boolean enabled,
            int authPerMinute,
            int captchaPerMinute,
            int emailCodePerHour) {
    }
}
