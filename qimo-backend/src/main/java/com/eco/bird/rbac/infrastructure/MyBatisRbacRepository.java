package com.eco.bird.rbac.infrastructure;

import com.eco.bird.rbac.domain.EffectiveAuthorization;
import com.eco.bird.rbac.domain.RbacPermission;
import com.eco.bird.rbac.domain.RbacRepository;
import com.eco.bird.rbac.domain.RbacRole;
import com.eco.bird.rbac.domain.RbacSnapshot;
import com.eco.bird.rbac.domain.RbacUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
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
                        row.getId(), row.getCode(), row.getName(), row.getDescription(),
                        Boolean.TRUE.equals(row.getBuiltIn()),
                        Boolean.TRUE.equals(row.getRootRole()),
                        Boolean.TRUE.equals(row.getDefaultRole())))
                .toList();
        List<RbacPermission> permissions = mapper.findPermissions().stream()
                .map(row -> new RbacPermission(
                        row.getId(), row.getCode(), row.getName(), row.getModule(),
                        row.getDescription(), Boolean.TRUE.equals(row.getBuiltIn())))
                .toList();
        List<RbacUser> users = mapper.findUsers().stream()
                .map(row -> new RbacUser(row.getId(), row.getUsername(), row.getNickname()))
                .toList();
        return new RbacSnapshot(
                roles,
                permissions,
                users,
                mapper.findRolePermissions().stream().collect(Collectors.groupingBy(
                        RbacRows.AssignmentRow::getOwnerId,
                        Collectors.mapping(RbacRows.AssignmentRow::getTargetId, Collectors.toList()))),
                mapper.findUserRoles().stream().collect(Collectors.groupingBy(
                        RbacRows.AssignmentRow::getOwnerId,
                        Collectors.mapping(RbacRows.AssignmentRow::getTargetId, Collectors.toList()))));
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
    public Integer createRole(String code, String name, String description) {
        mapper.insertRole(code, name, description);
        return mapper.findRoleIdByCode(code);
    }

    @Override
    public void updateRole(Integer roleId, String name, String description) {
        mapper.updateRole(roleId, name, description);
    }

    @Override
    public void deleteRole(Integer roleId) {
        mapper.deleteRole(roleId);
    }

    @Override
    public Integer createPermission(
            String code, String name, String module, String description, Integer sortOrder) {
        mapper.insertPermission(code, name, module, description, sortOrder);
        return mapper.findPermissions().stream()
                .filter(permission -> code.equals(permission.getCode()))
                .map(RbacRows.PermissionRow::getId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("权限创建失败"));
    }

    @Override
    public void updatePermission(
            Integer permissionId, String name, String module, String description) {
        mapper.updatePermission(permissionId, name, module, description);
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
}
