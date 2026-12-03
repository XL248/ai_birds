package com.eco.bird.rbac.api;

public record RoleCopyRequest(
        String code,
        String name,
        String description,
        Boolean copyPermissions,
        Boolean copyMembers) {
}
