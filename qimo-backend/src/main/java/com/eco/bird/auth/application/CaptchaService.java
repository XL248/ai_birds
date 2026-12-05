package com.eco.bird.auth.application;

import com.eco.bird.auth.api.CaptchaChallengeResponse;
import com.eco.bird.auth.config.AuthProperties;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CaptchaService {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 5;
    private static final int WIDTH = 160;
    private static final int HEIGHT = 56;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthChallengeStore store;
    private final AuthProperties properties;

    public CaptchaChallengeResponse create(String purpose, HttpServletRequest request) {
        if (properties.rateLimit().enabled()
                && !store.checkRate(
                "captcha-ip:" + RequestIdentity.clientIp(request),
                properties.rateLimit().captchaPerMinute(),
                Duration.ofMinutes(1))) {
            throw new AuthException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "请求过于频繁，请稍后重试");
        }
        String challengeId = UUID.randomUUID().toString();
        GeneratedCaptcha generated = generate();
        Duration ttl = properties.captcha().challengeTtl();
        store.saveCaptcha(
                challengeId,
                RequestIdentity.clientKey(request),
                purpose.toUpperCase(Locale.ROOT),
                answerHash(challengeId, generated.answer()),
                ttl);
        return new CaptchaChallengeResponse(challengeId, generated.imageDataUrl(), ttl.toSeconds());
    }

    public void validate(
            String purpose,
            String challengeId,
            String answer,
            HttpServletRequest request) {
        if (challengeId == null || challengeId.isBlank()
                || answer == null || answer.isBlank()) {
            throw new AuthException(
                    HttpStatus.PRECONDITION_REQUIRED,
                    "CAPTCHA_REQUIRED",
                    "请先完成图形验证码");
        }
        boolean valid = store.consumeCaptcha(
                challengeId,
                RequestIdentity.clientKey(request),
                purpose.toUpperCase(Locale.ROOT),
                answerHash(challengeId, answer.strip().toUpperCase(Locale.ROOT)));
        if (!valid) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "CAPTCHA_INVALID", "图形验证码错误或已失效");
        }
    }

    private GeneratedCaptcha generate() {
        StringBuilder answer = new StringBuilder(CODE_LENGTH);
        StringBuilder characters = new StringBuilder();
        for (int index = 0; index < CODE_LENGTH; index++) {
            char value = ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length()));
            answer.append(value);
            int x = 16 + index * 28;
            int y = 38 + RANDOM.nextInt(7) - 3;
            int angle = RANDOM.nextInt(25) - 12;
            characters.append("<text x=\"").append(x)
                    .append("\" y=\"").append(y)
                    .append("\" transform=\"rotate(").append(angle)
                    .append(' ').append(x).append(' ').append(y)
                    .append(")\" font-family=\"Consolas,monospace\" font-size=\"30\" ")
                    .append("font-weight=\"700\" fill=\"#173d2a\">")
                    .append(value).append("</text>");
        }
        StringBuilder noise = new StringBuilder();
        for (int index = 0; index < 7; index++) {
            noise.append("<line x1=\"").append(RANDOM.nextInt(WIDTH))
                    .append("\" y1=\"").append(RANDOM.nextInt(HEIGHT))
                    .append("\" x2=\"").append(RANDOM.nextInt(WIDTH))
                    .append("\" y2=\"").append(RANDOM.nextInt(HEIGHT))
                    .append("\" stroke=\"#7c927f\" stroke-width=\"1\" opacity=\"0.32\"/>");
        }
        String svg = """
                <svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d" viewBox="0 0 %d %d">
                  <rect width="100%%" height="100%%" fill="#edf4ee"/>
                  <g>%s</g><g>%s</g>
                </svg>
                """.formatted(WIDTH, HEIGHT, WIDTH, HEIGHT, noise, characters);
        String dataUrl = "data:image/svg+xml;base64,"
                + Base64.getEncoder().encodeToString(svg.getBytes(StandardCharsets.UTF_8));
        return new GeneratedCaptcha(answer.toString(), dataUrl);
    }

    private String answerHash(String challengeId, String answer) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(
                    (challengeId + ":" + answer).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private record GeneratedCaptcha(String answer, String imageDataUrl) {
    }
}
