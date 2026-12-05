package com.eco.bird.auth.application;

import com.eco.bird.auth.config.AuthProperties;
import com.eco.bird.auth.domain.AuthToken;
import com.eco.bird.entity.User;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtTokenServiceTest {
    private final JwtTokenService service = service("codex-jwt-test-secret-that-is-long-enough");

    @Test
    void issuesAndValidatesAccessAndRefreshTokens() {
        AuthToken token = service.issue(user(), "session-1");

        assertEquals(7, service.validateAccessToken(token.accessToken()).userId());
        assertEquals("session-1", service.validateAccessToken(token.accessToken()).sessionId());
        assertEquals(7, service.validateRefreshToken(token.refreshToken()).userId());
        assertNotEquals(token.accessToken(), token.refreshToken());
    }

    @Test
    void rejectsTokenTypeConfusionAndTampering() {
        AuthToken token = service.issue(user(), "session-2");

        assertThrows(AuthException.class,
                () -> service.validateAccessToken(token.refreshToken()));
        assertThrows(AuthException.class,
                () -> service.validateRefreshToken(token.accessToken()));
        assertThrows(AuthException.class,
                () -> service.validateAccessToken(token.accessToken() + "tampered"));
    }

    @Test
    void rejectsShortOrPlaceholderSecret() {
        assertThrows(IllegalStateException.class, () -> service("short"));
        assertThrows(IllegalStateException.class,
                () -> service("CHANGE_ME_WITH_AT_LEAST_32_RANDOM_BYTES"));
    }

    private JwtTokenService service(String secret) {
        AuthProperties properties = new AuthProperties(
                new AuthProperties.Jwt(
                        secret, "ai-birds-test", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AuthProperties.EmailCode(
                        Duration.ofMinutes(5), Duration.ofSeconds(60), ""),
                new AuthProperties.Captcha(
                        Duration.ofMinutes(2), 3, Duration.ofMinutes(10)),
                new AuthProperties.RateLimit(true, 30, 20, 10));
        return new JwtTokenService(new ObjectMapper(), properties);
    }

    private User user() {
        User user = new User();
        user.setId(7);
        user.setUsername("observer");
        user.setStatus("ACTIVE");
        return user;
    }
}
