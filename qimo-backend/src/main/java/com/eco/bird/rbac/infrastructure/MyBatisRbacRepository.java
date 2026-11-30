package com.eco.bird.rbac.infrastructure;

import com.eco.bird.rbac.domain.EffectiveAuthorization;
import com.eco.bird.rbac.domain.RbacAuditLog;
import com.eco.bird.rbac.domain.RbacDepartment;
import com.eco.bird.rbac.domain.RbacPermission;
import com.eco.bird.rbac.domain.RbacPermissionDependency;
import com.eco.bird.rbac.domain.RbacPermissionPackage;
import com.eco.bird.rbac.domain.RbacRepository;
import com.eco.bird.rbac.domain.RbacRole;
import com.eco.bird.rbac.domain.RbacSnapshot;
import com.eco.bird.rbac.domain.RbacUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class MyBatisRbacRepository implements RbacRepository {
    private final RbacMapper mapper;

    @Override
    public EffectiveAuthorization findEffectiveAuthorization(Integer userId) {
        return new EffectiveAuthorization(
                mapper.findRoleCodesByUser(userId),
                mapper.findPermissionCodesByUser(userId));
    }

    @Override
    public RbacSnapshot loadSnapshot() {
        List<RbacRole> roles = mapper.findRoles().stream()
                .map(row -> new RbacRole(
                        row.getId(),
                        row.getCode(),
                        row.getName(),
                        row.getDescription(),
                        Boolean.TRUE.equals(row.getBuiltIn()),
                        Boolean.TRUE.equals(row.getRootRole()),
                        Boolean.TRUE.equals(row.getDefaultRole()),
                        row.getStatus(),
                        row.getDataScope()))
                .toList();
        List<RbacPermission> permissions = mapper.findPermissions().stream()
                .map(row -> new RbacPermission(
                        row.getId(),
                        row.getCode(),
                        row.getName(),
                        row.getModule(),
                        row.getDescription(),
                        Boolean.TRUE.equals(row.getBuiltIn()),
                        row.getStatus(),
                        row.getRiskLevel()))
                .toList();
        List<RbacPermissionPackage> packages = mapper.findPermissionPackages().stream()
                .map(row -> new RbacPermissionPackage(
                        row.getId(), row.getCode(), row.getName(),
                        row.getDescription(), row.getStatus()))
                .toList();
        List<RbacPermissionDependency> dependencies = mapper.findPermissionDependencies().stream()
                .map(row -> new RbacPermissionDependency(
                        row.getPermissionId(), row.getRequiredPermissionId()))
                .toList();
        List<RbacDepartment> departments = mapper.findDepartments().stream()
                .map(row -> new RbacDepartment(
                        row.getId(),
                        row.getParentId(),
                        row.getCode(),
                        row.getName(),
                        row.getLeaderUserId(),
                        row.getStatus(),
                        Boolean.TRUE.equals(row.getDefaultDepartment()),
                        row.getSortOrder()))
                .toList();
        List<RbacUser> users = mapper.findUsers().stream()
                .map(row -> new RbacUser(
                        row.getId(), row.getUsername(), row.getNickname(),
                        row.getEmail(), row.getStatus()))
                .toList();
        return new RbacSnapshot(
                roles,
                permissions,
                packages,
                dependencies,
                departments,
                users,
                grouped(mapper.findRolePermissions()),
                grouped(mapper.findPackagePermissions()),
                grouped(mapper.findUserRoles()),
                grouped(mapper.findUserDepartments()),
                grouped(mapper.findRoleDataScopeDepartments()));
    }

    @Override
    public void replaceRolePermissions(Integer roleId, List<Integer> permissionIds) {
        mapper.deleteRolePermissions(roleId);
        if (!permissionIds.isEmpty()) {
            mapper.insertRolePermissions(roleId, permissionIds);
        }
    }

    @Override
    public void replaceUserRoles(Integer userId, List<Integer> roleIds) {
        mapper.deleteUserRoles(userId);
        if (!roleIds.isEmpty()) {
            mapper.insertUserRoles(userId, roleIds);
        }
    }

    @Override
    public Integer findRoleIdByCode(String roleCode) {
        return mapper.findRoleIdByCode(roleCode);
    }

    @Override
    public Integer findDefaultRoleId() {
        return mapper.findDefaultRoleId();
    }

    @Override
    public Integer findRootRoleId() {
        return mapper.findRootRoleId();
    }

    @Override
    public Integer findDefaultDepartmentId() {
        return mapper.findDefaultDepartmentId();
    }

    @Override
    public Integer findDepartmentIdByCode(String code) {
        return mapper.findDepartmentIdByCode(code);
    }

    @Override
    public Integer findPermissionIdByCode(String code) {
        return mapper.findPermissionIdByCode(code);
    }

    @Override
    public Integer createRole(String code, String name, String description) {
        mapper.insertRole(code, name, description);
        return mapper.findRoleIdByCode(code);
    }

    @Override
    public void updateRole(Integer roleId, String name, String description) {
        mapper.updateRole(roleId, name, description);
    }

    @Override
    public void updateRoleStatus(Integer roleId, String status) {
        mapper.updateRoleStatus(roleId, status);
    }

    @Override
    public void deleteRole(Integer roleId) {
        mapper.deleteRole(roleId);
    }

    @Override
    public Integer createPermission(
            String code,
            String name,
            String module,
            String description,
            Integer sortOrder,
            String riskLevel) {
        mapper.insertPermission(code, name, module, description, sortOrder, riskLevel);
        return mapper.findPermissionIdByCode(code);
    }

    @Override
    public void updatePermission(
            Integer permissionId,
            String name,
            String module,
            String description,
            String riskLevel) {
        mapper.updatePermission(permissionId, name, module, description, riskLevel);
    }

    @Override
    public void deletePermission(Integer permissionId) {
        mapper.deletePermission(permissionId);
    }

    @Override
    public int countRoleUsers(Integer roleId) {
        return mapper.countRoleUsers(roleId);
    }

    @Override
    public int countPermissionRoles(Integer permissionId) {
        return mapper.countPermissionRoles(permissionId);
    }

    @Override
    public void syncRootPermissions() {
        mapper.syncRootPermissions();
    }

    @Override
    public void replaceRoleDataScope(
            Integer roleId,
            String dataScope,
            List<Integer> departmentIds) {
        mapper.updateRoleDataScope(roleId, dataScope);
        mapper.deleteRoleDataScopeDepartments(roleId);
        if (!departmentIds.isEmpty()) {
            mapper.insertRoleDataScopeDepartments(roleId, departmentIds);
        }
    }

    @Override
    public Integer createDepartment(
            Integer parentId,
            String code,
            String name,
            Integer leaderUserId,
            int sortOrder) {
        mapper.insertDepartment(parentId, code, name, leaderUserId, sortOrder);
        return mapper.findDepartmentIdByCode(code);
    }

    @Override
    public void updateDepartment(
            Integer departmentId,
            Integer parentId,
            String name,
            Integer leaderUserId,
            String status,
            int sortOrder) {
        mapper.updateDepartment(
                departmentId, parentId, name, leaderUserId, status, sortOrder);
    }

    @Override
    public void deleteDepartment(Integer departmentId) {
        mapper.deleteDepartment(departmentId);
    }

    @Override
    public int countActiveDepartmentChildren(Integer departmentId) {
        return mapper.countActiveDepartmentChildren(departmentId);
    }

    @Override
    public void replaceUserDepartments(Integer userId, List<Integer> departmentIds) {
        mapper.deleteUserDepartments(userId);
        if (!departmentIds.isEmpty()) {
            mapper.insertUserDepartments(userId, departmentIds);
        }
    }

    @Override
    public void replaceDepartmentMembers(Integer departmentId, List<Integer> userIds) {
        Map<Integer, List<Integer>> current = grouped(mapper.findUserDepartments());
        LinkedHashSet<Integer> selected = new LinkedHashSet<>(userIds);
        current.forEach((userId, departmentIds) -> {
            if (!departmentIds.contains(departmentId)) {
                return;
            }
            List<Integer> updated = new ArrayList<>(departmentIds);
            if (selected.contains(userId)) {
                return;
            }
            updated.remove(departmentId);
            mapper.deleteUserDepartments(userId);
            if (!updated.isEmpty()) {
                mapper.insertUserDepartments(userId, updated);
            }
        });
        selected.stream()
                .filter(userId -> !current.getOrDefault(userId, List.of()).contains(departmentId))
                .forEach(userId -> {
                    List<Integer> updated = new ArrayList<>(
                            current.getOrDefault(userId, List.of()));
                    updated.add(departmentId);
                    mapper.deleteUserDepartments(userId);
                    mapper.insertUserDepartments(userId, updated);
                });
    }

    @Override
    public List<Integer> findUserIdsByRole(Integer roleId) {
        return mapper.findUserIdsByRole(roleId);
    }

    @Override
    public void assignUsersToRole(Integer roleId, List<Integer> userIds) {
        if (!userIds.isEmpty()) {
            mapper.insertUsersForRole(roleId, userIds);
        }
    }

    @Override
    public void updateUserStatus(Integer userId, String status) {
        mapper.updateUserStatus(userId, status);
    }

    @Override
    public void appendAuditLog(RbacAuditLog auditLog) {
        mapper.insertAuditLog(
                auditLog.operatorId(),
                auditLog.operatorName(),
                auditLog.targetType(),
                auditLog.targetId(),
                auditLog.action(),
                auditLog.beforeValue(),
                auditLog.afterValue(),
                auditLog.clientIp());
    }

    @Override
    public List<RbacAuditLog> findAuditLogs(int limit) {
        return mapper.findAuditLogs(limit).stream()
                .map(row -> new RbacAuditLog(
                        row.getId(),
                        row.getOperatorId(),
                        row.getOperatorName(),
                        row.getTargetType(),
                        row.getTargetId(),
                        row.getAction(),
                        row.getBeforeValue(),
                        row.getAfterValue(),
                        row.getClientIp(),
                        row.getCreatedAt()))
                .toList();
    }

    private Map<Integer, List<Integer>> grouped(
            List<RbacRows.AssignmentRow> assignments) {
        Map<Integer, List<Integer>> result = new LinkedHashMap<>();
        assignments.forEach(assignment ->
                result.computeIfAbsent(assignment.getOwnerId(), ignored -> new ArrayList<>())
                        .add(assignment.getTargetId()));
        return result;
    }
}
