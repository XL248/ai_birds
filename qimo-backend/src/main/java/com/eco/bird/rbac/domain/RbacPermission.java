package com.eco.bird.rbac.domain;

public record RbacPermission(
        Integer id,
        String code,
        String name,
        String module,
        String description,
        boolean builtIn,
        String status,
        String riskLevel) {
}
