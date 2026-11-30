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

    Integer findDefaultDepartmentId();

    Integer findDepartmentIdByCode(String code);

    Integer findPermissionIdByCode(String code);

    Integer createRole(String code, String name, String description);

    void updateRole(Integer roleId, String name, String description);

    void updateRoleStatus(Integer roleId, String status);

    void deleteRole(Integer roleId);

    Integer createPermission(
            String code,
            String name,
            String module,
            String description,
            Integer sortOrder,
            String riskLevel);

    void updatePermission(
            Integer permissionId,
            String name,
            String module,
            String description,
            String riskLevel);

    void deletePermission(Integer permissionId);

    int countRoleUsers(Integer roleId);

    int countPermissionRoles(Integer permissionId);

    void syncRootPermissions();

    void replaceRoleDataScope(Integer roleId, String dataScope, List<Integer> departmentIds);

    Integer createDepartment(
            Integer parentId,
            String code,
            String name,
            Integer leaderUserId,
            int sortOrder);

    void updateDepartment(
            Integer departmentId,
            Integer parentId,
            String name,
            Integer leaderUserId,
            String status,
            int sortOrder);

    void deleteDepartment(Integer departmentId);

    int countActiveDepartmentChildren(Integer departmentId);

    void replaceUserDepartments(Integer userId, List<Integer> departmentIds);

    void replaceDepartmentMembers(Integer departmentId, List<Integer> userIds);

    List<Integer> findUserIdsByRole(Integer roleId);

    void assignUsersToRole(Integer roleId, List<Integer> userIds);

    void updateUserStatus(Integer userId, String status);

    void appendAuditLog(RbacAuditLog auditLog);

    List<RbacAuditLog> findAuditLogs(int limit);
}
