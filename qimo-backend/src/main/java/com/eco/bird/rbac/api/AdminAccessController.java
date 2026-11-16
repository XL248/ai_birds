package com.eco.bird.rbac.api;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminAccessController {
    @GetMapping("/access")
    @PreAuthorize("hasAuthority('admin.console.access')")
    public ResponseEntity<Map<String, Object>> access(HttpSession session) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "accessGranted", true,
                "username", String.valueOf(session.getAttribute("username")),
                "message", "管理员后台访问权限校验通过"));
    }
}
