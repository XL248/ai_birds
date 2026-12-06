package com.eco.bird.rbac.api;

import java.util.List;

public record RbacDepartmentResponse(
        Integer id,
        Integer parentId,
        String code,
        String name,
        Integer leaderUserId,
        String status,
        boolean defaultDepartment,
        int sortOrder,
        List<Integer> memberIds) {
}
