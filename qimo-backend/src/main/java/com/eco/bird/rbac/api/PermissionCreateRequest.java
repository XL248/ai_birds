package com.eco.bird.rbac.api;

public record PermissionCreateRequest(
        String code,
        String name,
        String module,
        String description,
        String riskLevel) {
}
