package com.eco.bird.controller;

import com.eco.bird.auth.api.AuthTokenResponse;
import com.eco.bird.auth.api.CaptchaChallengeRequest;
import com.eco.bird.auth.api.CaptchaChallengeResponse;
import com.eco.bird.auth.api.EmailCodeRequest;
import com.eco.bird.auth.api.EmailCodeResponse;
import com.eco.bird.auth.api.LoginRequest;
import com.eco.bird.auth.api.RefreshTokenRequest;
import com.eco.bird.auth.api.RegisterRequest;
import com.eco.bird.auth.application.AuthService;
import com.eco.bird.auth.application.CaptchaService;
import com.eco.bird.auth.domain.AuthToken;
import com.eco.bird.entity.User;
import com.eco.bird.rbac.application.RbacService;
import com.eco.bird.rbac.domain.EffectiveAuthorization;
import com.eco.bird.security.CurrentUserProvider;
import com.eco.bird.security.RbacPrincipal;
import com.eco.bird.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final CaptchaService captchaService;
    private final UserService userService;
    private final RbacService rbacService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping("/captcha/challenge")
    public ResponseEntity<CaptchaChallengeResponse> captcha(
            @Valid @RequestBody CaptchaChallengeRequest body,
            HttpServletRequest request) {
        return ResponseEntity.ok(captchaService.create(body.purpose(), request));
    }

    @PostMapping("/email-code")
    public ResponseEntity<EmailCodeResponse> sendEmailCode(
            @Valid @RequestBody EmailCodeRequest body,
            HttpServletRequest request) {
        return ResponseEntity.ok(authService.sendEmailCode(body, request));
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @Valid @RequestBody RegisterRequest body,
            HttpServletRequest request) {
        AuthToken token = authService.register(body, request);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "注册成功",
                "token", AuthTokenResponse.from(token)));
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @Valid @RequestBody LoginRequest body,
            HttpServletRequest request) {
        AuthToken token = authService.login(body, request);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "登录成功",
                "token", AuthTokenResponse.from(token)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<Map<String, Object>> refresh(
            @Valid @RequestBody RefreshTokenRequest body,
            HttpServletRequest request) {
        AuthToken token = authService.refresh(body.refreshToken(), request);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "token", AuthTokenResponse.from(token)));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(Authentication authentication) {
        if (authentication != null
                && authentication.getPrincipal() instanceof RbacPrincipal principal) {
            authService.logout(principal.userId(), principal.sessionId());
        }
        return ResponseEntity.ok(Map.of("success", true, "message", "已安全退出"));
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof RbacPrincipal)) {
            return ResponseEntity.ok(Map.of(
                    "loggedIn", false,
                    "roles", List.of(),
                    "permissions", List.of()));
        }
        RbacPrincipal principal = currentUserProvider.require(authentication);
        User user = userService.getById(principal.userId());
        EffectiveAuthorization authorization =
                rbacService.effectiveAuthorization(principal.userId());
        return ResponseEntity.ok(Map.of(
                "loggedIn", true,
                "id", principal.userId(),
                "username", principal.username(),
                "nickname", user == null || user.getNickname() == null ? "" : user.getNickname(),

                "avatar", user == null || user.getAvatar() == null ? "" : user.getAvatar(),
                "email", user == null || user.getEmail() == null ? "" : user.getEmail(),
                "roles", authorization.roles(),
                "permissions", authorization.permissions()));
    }
}
