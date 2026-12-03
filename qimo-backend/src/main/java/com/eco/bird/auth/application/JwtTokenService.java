package com.eco.bird.auth.application;

import com.eco.bird.auth.config.AuthProperties;
import com.eco.bird.auth.domain.AccessTokenClaims;
import com.eco.bird.auth.domain.AuthToken;
import com.eco.bird.auth.domain.RefreshTokenClaims;
import com.eco.bird.entity.User;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class JwtTokenService {
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String ACCESS_TYPE = "access";
    private static final String REFRESH_TYPE = "refresh";
    private static final int MIN_SECRET_BYTES = 32;

    private final ObjectMapper objectMapper;
    private final AuthProperties.Jwt properties;
    private final byte[] secret;

    public JwtTokenService(ObjectMapper objectMapper, AuthProperties authProperties) {
        this.objectMapper = objectMapper;
        this.properties = authProperties.jwt();
        if (properties == null || properties.secret() == null || properties.secret().isBlank()) {
            throw new IllegalStateException("APP_JWT_SECRET must be configured");
        }
        this.secret = properties.secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < MIN_SECRET_BYTES || properties.secret().startsWith("CHANGE_ME_")) {
            throw new IllegalStateException("APP_JWT_SECRET must be at least 32 bytes and cannot use the placeholder");
        }
    }

    public AuthToken issue(User user, String sessionId) {
        Instant issuedAt = Instant.now();
        Instant accessExpiresAt = issuedAt.plus(properties.accessTtl());
        Instant refreshExpiresAt = issuedAt.plus(properties.refreshTtl());
        String accessToken = createToken(claims(
                user, sessionId, ACCESS_TYPE, issuedAt, accessExpiresAt));
        String refreshToken = createToken(claims(
                user, sessionId, REFRESH_TYPE, issuedAt, refreshExpiresAt));
        return new AuthToken(
                accessToken,
                refreshToken,
                "Bearer",
                properties.accessTtl().toSeconds(),
                user.getId(),
                sessionId,
                refreshExpiresAt);
    }

    public AccessTokenClaims validateAccessToken(String token) {
        JsonNode claims = verify(token, ACCESS_TYPE);
        return new AccessTokenClaims(
                intClaim(claims, "sub"),
                textClaim(claims, "username"),
                textClaim(claims, "sid"),
                Instant.ofEpochSecond(longClaim(claims, "exp")));
    }

    public RefreshTokenClaims validateRefreshToken(String token) {
        JsonNode claims = verify(token, REFRESH_TYPE);
        return new RefreshTokenClaims(
                intClaim(claims, "sub"),
                textClaim(claims, "sid"),
                Instant.ofEpochSecond(longClaim(claims, "exp")));
    }

    private Map<String, Object> claims(
            User user,
            String sessionId,
            String type,
            Instant issuedAt,
            Instant expiresAt) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", properties.issuer());
        claims.put("sub", user.getId());
        claims.put("username", user.getUsername());
        claims.put("sid", sessionId);
        claims.put("jti", UUID.randomUUID().toString());
        claims.put("type", type);
        claims.put("iat", issuedAt.getEpochSecond());
        claims.put("exp", expiresAt.getEpochSecond());
        return claims;
    }

    private String createToken(Map<String, Object> claims) {
        try {
            String header = encodeJson(Map.of("alg", "HS256", "typ", "JWT"));
            String payload = encodeJson(claims);
            String signingInput = header + "." + payload;
            return signingInput + "." + base64Url(sign(signingInput));
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to create JWT", exception);
        }
    }

    private JsonNode verify(String token, String expectedType) {
        if (token == null || token.isBlank()) {
            throw unauthorized();
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            throw unauthorized();
        }
        try {
            JsonNode header = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[0]));
            if (!"HS256".equals(header.path("alg").asText())) {
                throw unauthorized();
            }
            byte[] expected = sign(parts[0] + "." + parts[1]);
            byte[] actual = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expected, actual)) {
                throw unauthorized();
            }
            JsonNode claims = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
            if (!properties.issuer().equals(claims.path("iss").asText())
                    || !expectedType.equals(claims.path("type").asText())
                    || Instant.now().getEpochSecond() >= longClaim(claims, "exp")) {
                throw unauthorized();
            }
            return claims;
        } catch (AuthException exception) {
            throw exception;
        } catch (Exception exception) {
            throw unauthorized();
        }
    }

    private int intClaim(JsonNode claims, String name) {
        long value = longClaim(claims, name);
        if (value < 1 || value > Integer.MAX_VALUE) {
            throw unauthorized();
        }
        return (int) value;
    }

    private long longClaim(JsonNode claims, String name) {
        JsonNode value = claims.get(name);
        if (value == null || !value.canConvertToLong()) {
            throw unauthorized();
        }
        return value.longValue();
    }

    private String textClaim(JsonNode claims, String name) {
        JsonNode value = claims.get(name);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw unauthorized();
        }
        return value.asText();
    }

    private String encodeJson(Object value) throws Exception {
        return base64Url(objectMapper.writeValueAsBytes(value));
    }

    private String base64Url(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private byte[] sign(String value) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to sign JWT", exception);
        }
    }

    private AuthException unauthorized() {
        return new AuthException(
                HttpStatus.UNAUTHORIZED,
                "UNAUTHENTICATED",
                "登录状态已失效，请重新登录");
    }
}
