package com.eco.bird.rbac.domain;

public record RbacPermissionDependency(
        Integer permissionId,
        Integer requiredPermissionId) {
}
