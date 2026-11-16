package com.eco.bird.rbac.api;

import com.eco.bird.rbac.application.RbacService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/rbac")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('admin.rbac.manage')")
public class RbacAdminController {
    private final RbacService rbacService;

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> overview() {
        RbacOverviewResponse overview = rbacService.overview();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "roles", overview.roles(),
                "permissionGroups", overview.permissionGroups(),
                "users", overview.users()));
    }

    @PutMapping("/roles/{roleId}/permissions")
    public ResponseEntity<Map<String, Object>> updateRolePermissions(
            @PathVariable Integer roleId,
            @RequestBody RolePermissionsRequest request) {
        rbacService.updateRolePermissions(roleId, request.permissionIds());
        return ResponseEntity.ok(Map.of("success", true, "message", "角色权限已保存"));
    }

    @PutMapping("/users/{userId}/roles")
    public ResponseEntity<Map<String, Object>> updateUserRoles(
            @PathVariable Integer userId,
            @RequestBody UserRolesRequest request) {
        rbacService.updateUserRoles(userId, request.roleIds());
        return ResponseEntity.ok(Map.of("success", true, "message", "用户角色已保存"));
    }
}
