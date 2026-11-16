package com.eco.bird.rbac.api;

import java.util.List;

public record RbacOverviewResponse(
        List<RbacRoleResponse> roles,
        List<RbacPermissionGroupResponse> permissionGroups,
        List<RbacUserResponse> users) {
}
