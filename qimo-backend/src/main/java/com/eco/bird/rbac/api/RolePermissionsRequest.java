package com.eco.bird.rbac.api;

import java.util.List;

public record RolePermissionsRequest(List<Integer> permissionIds) {
}
