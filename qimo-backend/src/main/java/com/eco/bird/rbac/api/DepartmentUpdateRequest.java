package com.eco.bird.rbac.api;

public record DepartmentUpdateRequest(
        Integer parentId,
        String name,
        Integer leaderUserId,
        String status,
        Integer sortOrder) {
}
