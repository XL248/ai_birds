package com.eco.bird.rbac.api;

import com.eco.bird.rbac.application.RbacService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/rbac")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('admin.rbac.manage')")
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

    @PostMapping("/roles")
    public ResponseEntity<Map<String, Object>> createRole(
            @RequestBody RoleCreateRequest request) {
        rbacService.createRole(request.code(), request.name(), request.description());
        return ResponseEntity.ok(Map.of("success", true, "message", "角色已创建"));
    }

    @PutMapping("/roles/{roleId}")
    public ResponseEntity<Map<String, Object>> updateRole(
            @PathVariable Integer roleId,
            @RequestBody RoleUpdateRequest request) {
        rbacService.updateRole(roleId, request.name(), request.description());
        return ResponseEntity.ok(Map.of("success", true, "message", "角色信息已更新"));
    }

    @DeleteMapping("/roles/{roleId}")
    public ResponseEntity<Map<String, Object>> deleteRole(@PathVariable Integer roleId) {
        rbacService.deleteRole(roleId);
        return ResponseEntity.ok(Map.of("success", true, "message", "角色已删除"));
    }

    @PostMapping("/permissions")
    public ResponseEntity<Map<String, Object>> createPermission(
            @RequestBody PermissionCreateRequest request) {
        rbacService.createPermission(
                request.code(), request.name(), request.module(), request.description());
        return ResponseEntity.ok(Map.of("success", true, "message", "权限已创建"));
    }

    @PutMapping("/permissions/{permissionId}")
    public ResponseEntity<Map<String, Object>> updatePermission(
            @PathVariable Integer permissionId,
            @RequestBody PermissionUpdateRequest request) {
        rbacService.updatePermission(
                permissionId, request.name(), request.module(), request.description());
        return ResponseEntity.ok(Map.of("success", true, "message", "权限信息已更新"));
    }

    @DeleteMapping("/permissions/{permissionId}")
    public ResponseEntity<Map<String, Object>> deletePermission(
            @PathVariable Integer permissionId) {
        rbacService.deletePermission(permissionId);
        return ResponseEntity.ok(Map.of("success", true, "message", "权限已删除"));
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
