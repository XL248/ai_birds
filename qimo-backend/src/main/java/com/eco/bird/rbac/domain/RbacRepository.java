package com.eco.bird.rbac.domain;

import java.util.List;

public interface RbacRepository {
    EffectiveAuthorization findEffectiveAuthorization(Integer userId);

    RbacSnapshot loadSnapshot();

    void replaceRolePermissions(Integer roleId, List<Integer> permissionIds);

    void replaceUserRoles(Integer userId, List<Integer> roleIds);

    Integer findRoleIdByCode(String roleCode);

    Integer findDefaultRoleId();

    Integer findRootRoleId();

    Integer createRole(String code, String name, String description);

    void updateRole(Integer roleId, String name, String description);

    void deleteRole(Integer roleId);

    Integer createPermission(
            String code, String name, String module, String description, Integer sortOrder);

    void updatePermission(
            Integer permissionId, String name, String module, String description);

    void deletePermission(Integer permissionId);

    int countRoleUsers(Integer roleId);

    int countPermissionRoles(Integer permissionId);

    void syncRootPermissions();
}
