package com.eco.bird.rbac.api;

import java.util.List;

public record RbacPermissionPackageResponse(
        Integer id,
        String code,
        String name,
        String description,
        List<Integer> permissionIds) {
}
