package com.eco.bird.rbac.domain;

public record RbacPermissionPackage(
        Integer id,
        String code,
        String name,
        String description,
        String status) {
}
