package com.eco.bird.rbac.api;

public record RbacPermissionResponse(
        Integer id,
        String code,
        String name,
        String description,
        boolean builtIn,
        String status,
        String riskLevel) {
}
