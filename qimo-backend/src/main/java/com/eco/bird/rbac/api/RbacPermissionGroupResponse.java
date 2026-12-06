package com.eco.bird.rbac.api;

import java.util.List;

public record RbacPermissionGroupResponse(
        String module,
        List<RbacPermissionResponse> permissions) {
}
