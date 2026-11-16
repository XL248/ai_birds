package com.eco.bird.rbac.domain;

import java.util.List;

public interface RbacRepository {
    EffectiveAuthorization findEffectiveAuthorization(Integer userId);

    RbacSnapshot loadSnapshot();

    void replaceRolePermissions(Integer roleId, List<Integer> permissionIds);

    void replaceUserRoles(Integer userId, List<Integer> roleIds);

    Integer findRoleIdByCode(String roleCode);
}
