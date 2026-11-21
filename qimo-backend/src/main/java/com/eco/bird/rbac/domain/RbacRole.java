package com.eco.bird.rbac.domain;

public record RbacRole(
        Integer id,
        String code,
        String name,
        String description,
        boolean builtIn,
        boolean rootRole,
        boolean defaultRole) {
}
