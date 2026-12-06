package com.eco.bird.rbac.domain;

import java.util.List;
import java.util.Map;

public record RbacSnapshot(
        List<RbacRole> roles,
        List<RbacPermission> permissions,
        List<RbacPermissionPackage> permissionPackages,
        List<RbacPermissionDependency> permissionDependencies,
        List<RbacDepartment> departments,
        List<RbacUser> users,
        Map<Integer, List<Integer>> rolePermissionIds,
        Map<Integer, List<Integer>> packagePermissionIds,
        Map<Integer, List<Integer>> userRoleIds,
        Map<Integer, List<Integer>> userDepartmentIds,
        Map<Integer, List<Integer>> roleDataScopeDepartmentIds) {
}
