package com.eco.bird.rbac.api;

public record DepartmentCreateRequest(
        Integer parentId,
        String code,
        String name,
        Integer leaderUserId,
        Integer sortOrder) {
}
