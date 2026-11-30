package com.eco.bird.rbac.api;

import java.util.List;

public record RbacRoleResponse(
        Integer id,
        String code,
        String name,
        String description,
        boolean builtIn,
        boolean rootRole,
        boolean defaultRole,
        String status,
        String dataScope,
        int userCount,
        List<Integer> permissionIds,
        List<Integer> dataScopeDepartmentIds) {
}
