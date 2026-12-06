package com.eco.bird.auth.application;

import com.eco.bird.auth.api.EmailCodeRequest;
import com.eco.bird.auth.api.EmailCodeResponse;
import com.eco.bird.auth.api.LoginRequest;
import com.eco.bird.auth.api.RegisterRequest;
import com.eco.bird.auth.config.AuthProperties;
import com.eco.bird.auth.domain.AuthToken;
import com.eco.bird.auth.domain.EmailPurpose;
import com.eco.bird.auth.domain.RefreshTokenClaims;
import com.eco.bird.auth.infrastructure.persistence.AuthSecurityEventMapper;
import com.eco.bird.auth.infrastructure.persistence.AuthSessionMapper;
import com.eco.bird.entity.User;
import com.eco.bird.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AuthService {
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_\\u4e00-\\u9fa5]{2,32}");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final AuthSessionMapper sessionMapper;
    private final AuthSecurityEventMapper eventMapper;
    private final AuthChallengeStore store;
    private final CaptchaService captchaService;
    private final EmailCodeSender emailCodeSender;
    private final AuthProperties properties;

    @Transactional
    public AuthToken register(RegisterRequest request, HttpServletRequest httpRequest) {
        rateLimit("auth-ip:" + RequestIdentity.clientIp(httpRequest),
                properties.rateLimit().authPerMinute(), Duration.ofMinutes(1));
        String username = request.username().strip();
        String email = normalizeEmail(request.email());
        validateUsername(username);
        validatePassword(request.password());
        if (userService.findByUsername(username) != null) {
            throw new AuthException(HttpStatus.CONFLICT, "ACCOUNT_EXISTS", "用户名已被注册");
        }
        if (userService.findByEmail(email) != null) {
            throw new AuthException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "邮箱已被注册");
        }
        String codeKey = emailCodeKey(email, EmailPurpose.REGISTER);
        if (!store.consumeEmailCode(
                codeKey,
                EmailCodeHasher.hash(email, EmailPurpose.REGISTER, request.emailCode()))) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "EMAIL_CODE_INVALID", "邮箱验证码错误或已失效");
        }
        if (!userService.register(username, email, request.password())) {
            throw new AuthException(HttpStatus.CONFLICT, "ACCOUNT_EXISTS", "用户名或邮箱已被注册");
        }
        User user = userService.findByUsername(username);
        userService.markLogin(user.getId());
        event(user.getId(), "REGISTER", "邮箱验证码注册成功", httpRequest);
        return issueNewSession(user, httpRequest);
    }

    @Transactional
    public AuthToken login(LoginRequest request, HttpServletRequest httpRequest) {
        rateLimit("auth-ip:" + RequestIdentity.clientIp(httpRequest),
                properties.rateLimit().authPerMinute(), Duration.ofMinutes(1));
        String type = request.loginType().strip().toUpperCase(Locale.ROOT);
        return switch (type) {
            case "PASSWORD" -> loginWithPassword(request, httpRequest);
            case "EMAIL_CODE" -> loginWithEmailCode(request, httpRequest);
            default -> throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "LOGIN_TYPE_INVALID",
                    "loginType 必须是 PASSWORD 或 EMAIL_CODE");
        };
    }

    @Transactional
    public AuthToken refresh(String refreshToken, HttpServletRequest request) {
        try {
            RefreshTokenClaims claims = jwtTokenService.validateRefreshToken(refreshToken);
            if (sessionMapper.isActive(claims.sessionId(), claims.userId()) == 0) {
                throw refreshInvalid();
            }
            User user = userService.getById(claims.userId());
            if (user == null) {
                throw refreshInvalid();
            }
            requireActive(user);
            AuthToken token = jwtTokenService.issue(user, claims.sessionId());
            sessionMapper.touch(
                    claims.sessionId(),
                    user.getId(),
                    LocalDateTime.ofInstant(token.refreshExpiresAt(), ZoneId.systemDefault()));
            event(user.getId(), "REFRESH", "访问令牌已刷新", request);
            return token;
        } catch (AuthException exception) {
            if ("REFRESH_TOKEN_INVALID".equals(exception.code())
                    || "UNAUTHENTICATED".equals(exception.code())) {
                throw refreshInvalid();
            }
            throw exception;
        }
    }

    public void logout(Integer userId, String sessionId) {
        if (userId != null && sessionId != null) {
            sessionMapper.revoke(sessionId, userId);
        }
    }

    public EmailCodeResponse sendEmailCode(EmailCodeRequest request, HttpServletRequest httpRequest) {
        EmailPurpose purpose = EmailPurpose.from(request.purpose());
        captchaService.validate(
                purpose.name(),
                request.captchaChallengeId(),
                request.captchaAnswer(),
                httpRequest);
        rateLimit("email-code-ip:" + RequestIdentity.clientIp(httpRequest),
                properties.rateLimit().emailCodePerHour(), Duration.ofHours(1));
        String email = normalizeEmail(request.email());
        String cooldownKey = emailCodeKey(email, purpose);
        if (!store.reserveEmailSend(cooldownKey, properties.emailCode().retryAfter())) {
            throw new AuthException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "EMAIL_CODE_TOO_FREQUENT",
                    "验证码发送过于频繁，请稍后重试");
        }
        if (purpose == EmailPurpose.LOGIN && userService.findByEmail(email) == null) {
            return emailCodeResponse();
        }
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        store.saveEmailCode(
                cooldownKey,
                EmailCodeHasher.hash(email, purpose, code),
                properties.emailCode().ttl());
        try {
            emailCodeSender.send(email, purpose, code);
        } catch (RuntimeException exception) {
            store.releaseEmailSend(cooldownKey);
            throw exception;
        }
        event(null, "EMAIL_CODE", "已发送" + purpose.name() + "验证码", httpRequest);
        return emailCodeResponse();
    }

    @Transactional
    public boolean changePassword(
            Integer userId,
            String oldPassword,
            String newPassword,
            HttpServletRequest request) {
        validatePassword(newPassword);
        boolean changed = userService.changePassword(userId, oldPassword, newPassword);
        if (!changed) {
            return false;
        }
        sessionMapper.revokeAll(userId);
        event(userId, "PASSWORD_CHANGED", "密码已修改，全部登录会话已撤销", request);
        return true;
    }

    private AuthToken loginWithPassword(LoginRequest request, HttpServletRequest httpRequest) {
        if (request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "PARAM_INVALID", "请输入用户名和密码");
        }
        String username = request.username().strip();
        String clientKey = RequestIdentity.clientKey(httpRequest);
        String failureKey = riskKey(username, clientKey);
        if (store.current(failureKey) >= properties.captcha().maxLoginFailures()) {
            captchaService.validate(
                    "LOGIN",
                    request.captchaChallengeId(),
                    request.captchaAnswer(),
                    httpRequest);
        }
        User user = userService.findByUsername(username);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            long failures = store.increment(failureKey, properties.captcha().failureWindow());
            if (user != null) {
                event(user.getId(), "LOGIN_FAILED", "密码登录失败", httpRequest);
            }
            if (failures >= properties.captcha().maxLoginFailures()) {
                throw new AuthException(
                        HttpStatus.PRECONDITION_REQUIRED,
                        "CAPTCHA_REQUIRED",
                        "密码错误，请完成人机验证后重试");
            }
            throw new AuthException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "用户名或密码错误");
        }
        requireActive(user);
        store.reset(failureKey);
        userService.markLogin(user.getId());
        event(user.getId(), "LOGIN_SUCCESS", "密码登录成功", httpRequest);
        return issueNewSession(user, httpRequest);
    }

    private AuthToken loginWithEmailCode(LoginRequest request, HttpServletRequest httpRequest) {
        if (request.email() == null || request.email().isBlank()
                || request.emailCode() == null || request.emailCode().isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "PARAM_INVALID", "请输入邮箱和验证码");
        }
        String email = normalizeEmail(request.email());
        User user = userService.findByEmail(email);
        String key = emailCodeKey(email, EmailPurpose.LOGIN);
        boolean valid = store.consumeEmailCode(
                key,
                EmailCodeHasher.hash(email, EmailPurpose.LOGIN, request.emailCode()));
        if (user == null || !valid) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "EMAIL_CODE_INVALID", "邮箱验证码错误或已失效");
        }
        requireActive(user);
        userService.markLogin(user.getId());
        event(user.getId(), "LOGIN_SUCCESS", "邮箱验证码登录成功", httpRequest);
        return issueNewSession(user, httpRequest);
    }

    private AuthToken issueNewSession(User user, HttpServletRequest request) {
        String sessionId = UUID.randomUUID().toString();
        AuthToken token = jwtTokenService.issue(user, sessionId);
        sessionMapper.insert(
                sessionId,
                user.getId(),
                truncate(RequestIdentity.clientIp(request), 45),
                truncate(request.getHeader("User-Agent"), 255),
                LocalDateTime.ofInstant(token.refreshExpiresAt(), ZoneId.systemDefault()));
        return token;
    }

    private void requireActive(User user) {
        if (user.getStatus() != null && !"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new AuthException(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "账号已被停用");
        }
    }

    private void validateUsername(String username) {
        if (!USERNAME.matcher(username).matches()) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "PARAM_INVALID",
                    "用户名需为2-32位字母、数字、下划线或汉字");
        }
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 6 || password.length() > 64) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "PARAM_INVALID", "密码需为6-64个字符");
        }
    }

    private String normalizeEmail(String email) {
        String normalized = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(normalized).matches()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "PARAM_INVALID", "邮箱格式不正确");
        }
        return normalized;
    }

    private void rateLimit(String key, int limit, Duration window) {
        if (properties.rateLimit().enabled() && !store.checkRate(key, limit, window)) {
            throw new AuthException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMITED",
                    "请求过于频繁，请稍后重试");
        }
    }

    private void event(
            Integer userId,
            String type,
            String description,
            HttpServletRequest request) {
        eventMapper.insert(
                userId,
                type,
                description,
                truncate(RequestIdentity.clientIp(request), 45),
                truncate(request.getHeader("User-Agent"), 255));
    }

    private String riskKey(String username, String clientKey) {
        return "risk:" + EmailCodeHasher.hash(
                username.toLowerCase(Locale.ROOT), EmailPurpose.LOGIN, clientKey);
    }

    private String emailCodeKey(String email, EmailPurpose purpose) {
        return email + ":" + purpose.name();
    }

    private EmailCodeResponse emailCodeResponse() {
        return new EmailCodeResponse(
                properties.emailCode().ttl().toSeconds(),
                properties.emailCode().retryAfter().toSeconds());
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private AuthException refreshInvalid() {
        return new AuthException(
                HttpStatus.UNAUTHORIZED,
                "REFRESH_TOKEN_INVALID",
                "登录状态已失效，请重新登录");
    }
}
