package com.eco.bird.rbac.domain;

import java.util.List;
import java.util.Map;

public record RbacSnapshot(
        List<RbacRole> roles,
        List<RbacPermission> permissions,
        List<RbacUser> users,
        Map<Integer, List<Integer>> rolePermissionIds,
        Map<Integer, List<Integer>> userRoleIds) {
}
