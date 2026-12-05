package com.eco.bird.auth.infrastructure.mail;

import com.eco.bird.auth.application.AuthException;
import com.eco.bird.auth.config.AuthProperties;
import com.eco.bird.auth.domain.EmailPurpose;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class SmtpEmailCodeSenderTest {
    @Test
    void reportsMissingSmtpPlaceholderConfiguration() {
        AuthProperties properties = new AuthProperties(
                new AuthProperties.Jwt(
                        "codex-jwt-test-secret-that-is-long-enough",
                        "ai-birds-test",
                        Duration.ofMinutes(15),
                        Duration.ofDays(7)),
                new AuthProperties.EmailCode(
                        Duration.ofMinutes(5), Duration.ofSeconds(60), ""),
                new AuthProperties.Captcha(
                        Duration.ofMinutes(2), 3, Duration.ofMinutes(10)),
                new AuthProperties.RateLimit(true, 30, 20, 10));
        SmtpEmailCodeSender sender =
                new SmtpEmailCodeSender(mock(JavaMailSender.class), properties);

        AuthException exception = assertThrows(
                AuthException.class,
                () -> sender.send("observer@example.com", EmailPurpose.LOGIN, "123456"));
        assertEquals("SMTP_NOT_CONFIGURED", exception.code());
    }
}
