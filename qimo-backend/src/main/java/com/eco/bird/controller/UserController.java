package com.eco.bird.controller;

import com.eco.bird.auth.application.AuthService;
import com.eco.bird.dto.UserProfileDTO;
import com.eco.bird.security.CurrentUserProvider;
import com.eco.bird.media.MediaStorageService;
import com.eco.bird.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuthService authService;
    private final CurrentUserProvider currentUserProvider;
    private final MediaStorageService mediaStorageService;

    @GetMapping("/profile")
    @PreAuthorize("hasAuthority('user.profile.read')")
    public ResponseEntity<Map<String, Object>> profile(Authentication authentication) {
        Integer userId = currentUserProvider.requireUserId(authentication);
        UserProfileDTO profile = userService.getProfile(userId);
        if (profile == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "用户不存在"));
        }
        return ResponseEntity.ok(Map.of("success", true, "profile", profile));
    }

    @PutMapping("/profile")
    @PreAuthorize("hasAuthority('user.profile.update')")
    public ResponseEntity<Map<String, Object>> updateProfile(
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        Integer userId = currentUserProvider.requireUserId(authentication);
        String nickname = body.get("nickname");
        String bio = body.get("bio");
        if (nickname != null && nickname.length() > 32) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "昵称不超过32字符"));
        }
        if (bio != null && bio.length() > 500) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "简介不超过500字符"));
        }
        boolean success = userService.updateProfile(userId, nickname, bio);
        if (!success) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "更新失败"));
        }
        return ResponseEntity.ok(Map.of("success", true, "message", "资料已更新"));
    }

    /** 设置/清空头像。传空字符串表示恢复默认首字母头像。 */
    @PutMapping("/avatar")
    @PreAuthorize("hasAuthority('user.profile.update')")
    public ResponseEntity<Map<String, Object>> updateAvatar(
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        Integer userId = currentUserProvider.requireUserId(authentication);
        String avatar = body.getOrDefault("avatar", "");
        UserProfileDTO current = userService.getProfile(userId);
        String previous = current == null ? null : current.getAvatar();
        boolean success = userService.updateAvatar(userId, avatar);
        if (!success) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "头像更新失败"));
        }
        if (previous != null && !previous.isBlank()
                && !previous.equals(avatar) && previous.startsWith("/uploads/avatars/")) {
            mediaStorageService.deleteByUrl(previous);
        }
        return ResponseEntity.ok(Map.of(
                "success", true,
                "avatar", avatar == null ? "" : avatar,
                "message", "头像已更新"));
    }

    @PutMapping("/password")
    @PreAuthorize("hasAuthority('user.password.update')")
    public ResponseEntity<Map<String, Object>> changePassword(
            @RequestBody Map<String, String> body,
            Authentication authentication,
            HttpServletRequest request) {
        Integer userId = currentUserProvider.requireUserId(authentication);
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");
        if (oldPassword == null || newPassword == null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "请填写旧密码和新密码"));
        }
        boolean success = authService.changePassword(userId, oldPassword, newPassword, request);
        if (!success) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "旧密码不正确"));
        }
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "密码已更新，请重新登录"));
    }
}
