package com.eco.bird.rbac.api;

public record PermissionUpdateRequest(
        String name,
        String module,
        String description,
        String riskLevel) {
}
