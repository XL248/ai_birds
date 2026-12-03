package com.eco.bird.rbac.api;

public record RbacPermissionDependencyResponse(
        Integer permissionId,
        Integer requiredPermissionId) {
}
