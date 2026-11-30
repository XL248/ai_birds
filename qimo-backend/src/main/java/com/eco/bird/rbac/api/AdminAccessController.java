package com.eco.bird.rbac.api;

import com.eco.bird.security.CurrentUserProvider;
import com.eco.bird.security.RbacPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminAccessController {
    private final CurrentUserProvider currentUserProvider;

    public AdminAccessController(CurrentUserProvider currentUserProvider) {
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/access")
    @PreAuthorize("hasAuthority('admin.console.access')")
    public ResponseEntity<Map<String, Object>> access(Authentication authentication) {
        RbacPrincipal principal = currentUserProvider.require(authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "accessGranted", true,
                "username", principal.username(),
                "message", "管理员后台访问权限校验通过"));
    }
}
