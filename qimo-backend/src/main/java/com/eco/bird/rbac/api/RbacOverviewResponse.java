package com.eco.bird.rbac.api;

import java.util.List;

public record RbacOverviewResponse(
        List<RbacRoleResponse> roles,
        List<RbacPermissionGroupResponse> permissionGroups,
        List<RbacPermissionPackageResponse> permissionPackages,
        List<RbacPermissionDependencyResponse> permissionDependencies,
        List<RbacDepartmentResponse> departments,
        List<RbacUserResponse> users,
        List<RbacAuditLogResponse> auditLogs) {
}
