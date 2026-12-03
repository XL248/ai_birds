package com.eco.bird.rbac.domain;

public record RbacDepartment(
        Integer id,
        Integer parentId,
        String code,
        String name,
        Integer leaderUserId,
        String status,
        boolean defaultDepartment,
        int sortOrder) {
}
