package com.eco.bird.rbac.api;

import com.eco.bird.auth.application.RequestIdentity;
import com.eco.bird.rbac.application.RbacDataScopeService;
import com.eco.bird.rbac.application.RbacService;
import com.eco.bird.rbac.domain.RbacDataScope;
import com.eco.bird.rbac.domain.RbacOperator;
import com.eco.bird.security.CurrentUserProvider;
import com.eco.bird.security.RbacPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/rbac")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('admin.rbac.manage')")
public class RbacAdminController {
    private final RbacService rbacService;
    private final RbacDataScopeService dataScopeService;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> overview() {
        RbacOverviewResponse overview = rbacService.overview();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "roles", overview.roles(),
                "permissionGroups", overview.permissionGroups(),
                "permissionPackages", overview.permissionPackages(),
                "permissionDependencies", overview.permissionDependencies(),
                "departments", overview.departments(),
                "users", overview.users(),
                "auditLogs", overview.auditLogs()));
    }

    @GetMapping("/audit")
    public ResponseEntity<Map<String, Object>> audit(
            @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "auditLogs", rbacService.auditLogs(limit)));
    }

    @GetMapping("/data-scope/me")
    public ResponseEntity<Map<String, Object>> myDataScope(Authentication authentication) {
        RbacPrincipal principal = currentUserProvider.require(authentication);
        RbacDataScope scope = dataScopeService.resolve(principal.userId());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "allData", scope.allData(),
                "selfAllowed", scope.selfAllowed(),
                "departmentIds", scope.departmentIds()));
    }

    @PostMapping("/roles")
    public ResponseEntity<Map<String, Object>> createRole(
            @RequestBody RoleCreateRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.createRole(
                request.code(), request.name(), request.description(), operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "角色已创建"));
    }

    @PostMapping("/roles/{roleId}/copy")
    public ResponseEntity<Map<String, Object>> copyRole(
            @PathVariable Integer roleId,
            @RequestBody RoleCopyRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.copyRole(roleId, request, operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "角色已复制"));
    }

    @PutMapping("/roles/{roleId}")
    public ResponseEntity<Map<String, Object>> updateRole(
            @PathVariable Integer roleId,
            @RequestBody RoleUpdateRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.updateRole(
                roleId, request.name(), request.description(), operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "角色信息已更新"));
    }

    @PutMapping("/roles/{roleId}/status")
    public ResponseEntity<Map<String, Object>> updateRoleStatus(
            @PathVariable Integer roleId,
            @RequestBody RoleStatusRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.updateRoleStatus(
                roleId, request.status(), operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "角色状态已更新"));
    }

    @PutMapping("/roles/{roleId}/data-scope")
    public ResponseEntity<Map<String, Object>> updateRoleDataScope(
            @PathVariable Integer roleId,
            @RequestBody RoleDataScopeRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.updateRoleDataScope(
                roleId, request, operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "数据范围已更新"));
    }

    @DeleteMapping("/roles/{roleId}")
    public ResponseEntity<Map<String, Object>> deleteRole(
            @PathVariable Integer roleId,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.deleteRole(roleId, operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "角色已删除"));
    }

    @PostMapping("/permissions")
    public ResponseEntity<Map<String, Object>> createPermission(
            @RequestBody PermissionCreateRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.createPermission(request, operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "权限已创建"));
    }

    @PutMapping("/permissions/{permissionId}")
    public ResponseEntity<Map<String, Object>> updatePermission(
            @PathVariable Integer permissionId,
            @RequestBody PermissionUpdateRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.updatePermission(
                permissionId, request, operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "权限信息已更新"));
    }

    @DeleteMapping("/permissions/{permissionId}")
    public ResponseEntity<Map<String, Object>> deletePermission(
            @PathVariable Integer permissionId,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.deletePermission(permissionId, operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "权限已删除"));
    }

    @PostMapping("/departments")
    public ResponseEntity<Map<String, Object>> createDepartment(
            @RequestBody DepartmentCreateRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.createDepartment(request, operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "部门已创建"));
    }

    @PutMapping("/departments/{departmentId}")
    public ResponseEntity<Map<String, Object>> updateDepartment(
            @PathVariable Integer departmentId,
            @RequestBody DepartmentUpdateRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.updateDepartment(
                departmentId, request, operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "部门已更新"));
    }

    @DeleteMapping("/departments/{departmentId}")
    public ResponseEntity<Map<String, Object>> deleteDepartment(
            @PathVariable Integer departmentId,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.deleteDepartment(departmentId, operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "部门已删除"));
    }

    @PutMapping("/departments/{departmentId}/members")
    public ResponseEntity<Map<String, Object>> updateDepartmentMembers(
            @PathVariable Integer departmentId,
            @RequestBody DepartmentMembersRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.updateDepartmentMembers(
                departmentId, request.userIds(), operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "部门成员已更新"));
    }

    @PutMapping("/roles/{roleId}/permissions")
    public ResponseEntity<Map<String, Object>> updateRolePermissions(
            @PathVariable Integer roleId,
            @RequestBody RolePermissionsRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.updateRolePermissions(
                roleId, request.permissionIds(), operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "角色权限已保存"));
    }

    @PutMapping("/users/{userId}/roles")
    public ResponseEntity<Map<String, Object>> updateUserRoles(
            @PathVariable Integer userId,
            @RequestBody UserRolesRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.updateUserRoles(
                userId, request.roleIds(), operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "用户角色已保存"));
    }

    @PutMapping("/users/{userId}/departments")
    public ResponseEntity<Map<String, Object>> updateUserDepartments(
            @PathVariable Integer userId,
            @RequestBody UserDepartmentsRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.updateUserDepartments(
                userId, request.departmentIds(), operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "用户部门已保存"));
    }

    @PutMapping("/users/{userId}/status")
    public ResponseEntity<Map<String, Object>> updateUserStatus(
            @PathVariable Integer userId,
            @RequestBody UserStatusRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        rbacService.updateUserStatus(
                userId, request.status(), operator(authentication, httpRequest));
        return ResponseEntity.ok(Map.of("success", true, "message", "用户状态已更新"));
    }

    private RbacOperator operator(
            Authentication authentication,
            HttpServletRequest request) {
        RbacPrincipal principal = currentUserProvider.require(authentication);
        return new RbacOperator(
                principal.userId(),
                principal.username(),
                RequestIdentity.clientIp(request));
    }
}
