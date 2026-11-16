package com.eco.bird.rbac.application;

import com.eco.bird.rbac.api.RbacOverviewResponse;
import com.eco.bird.rbac.api.RbacPermissionGroupResponse;
import com.eco.bird.rbac.api.RbacPermissionResponse;
import com.eco.bird.rbac.api.RbacRoleResponse;
import com.eco.bird.rbac.api.RbacUserResponse;
import com.eco.bird.rbac.domain.EffectiveAuthorization;
import com.eco.bird.rbac.domain.RbacPermission;
import com.eco.bird.rbac.domain.RbacRepository;
import com.eco.bird.rbac.domain.RbacRole;
import com.eco.bird.rbac.domain.RbacSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RbacService {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_SUPER_ADMIN = "SUPER_ADMIN";
    public static final String PERMISSION_ADMIN_CONSOLE = "admin.console.access";
    public static final String PERMISSION_RBAC_MANAGE = "admin.rbac.manage";

    private final RbacRepository repository;

    public EffectiveAuthorization effectiveAuthorization(Integer userId) {
        return repository.findEffectiveAuthorization(userId);
    }

    @Transactional
    public void assignDefaultRole(Integer userId) {
        EffectiveAuthorization current = effectiveAuthorization(userId);
        if (!current.roles().isEmpty()) {
            return;
        }
        Integer userRoleId = repository.findRoleIdByCode(ROLE_USER);
        if (userRoleId == null) {
            throw new IllegalStateException("RBAC 普通用户角色不存在");
        }
        repository.replaceUserRoles(userId, List.of(userRoleId));
    }

    @Transactional(readOnly = true)
    public RbacOverviewResponse overview() {
        return toResponse(repository.loadSnapshot());
    }

    @Transactional
    public void updateRolePermissions(Integer roleId, List<Integer> permissionIds) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacRole role = findRole(snapshot.roles(), roleId);
        if (ROLE_SUPER_ADMIN.equals(role.code())) {
            throw new IllegalArgumentException("超级管理员固定拥有全部权限");
        }

        Set<Integer> normalizedIds = normalize(permissionIds);
        Set<Integer> availableIds = snapshot.permissions().stream()
                .map(RbacPermission::id)
                .collect(Collectors.toSet());
        if (!availableIds.containsAll(normalizedIds)) {
            throw new IllegalArgumentException("包含不存在的权限");
        }

        Integer rbacManageId = snapshot.permissions().stream()
                .filter(permission -> PERMISSION_RBAC_MANAGE.equals(permission.code()))
                .map(RbacPermission::id)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少权限管理权限点"));
        if (normalizedIds.contains(rbacManageId)) {
            throw new IllegalArgumentException("权限管理只能由超级管理员拥有");
        }
        repository.replaceRolePermissions(roleId, List.copyOf(normalizedIds));
    }

    @Transactional
    public void updateUserRoles(Integer userId, List<Integer> roleIds) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        boolean userExists = snapshot.users().stream().anyMatch(user -> user.id().equals(userId));
        if (!userExists) {
            throw new IllegalArgumentException("用户不存在");
        }

        Set<Integer> normalizedIds = normalize(roleIds);
        if (normalizedIds.isEmpty()) {
            throw new IllegalArgumentException("至少需要为用户分配一个角色");
        }
        Map<Integer, RbacRole> roleById = snapshot.roles().stream()
                .collect(Collectors.toMap(RbacRole::id, role -> role));
        if (!roleById.keySet().containsAll(normalizedIds)) {
            throw new IllegalArgumentException("包含不存在的角色");
        }

        RbacRole superAdminRole = snapshot.roles().stream()
                .filter(role -> ROLE_SUPER_ADMIN.equals(role.code()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少超级管理员角色"));
        List<Integer> currentRoleIds = snapshot.userRoleIds().getOrDefault(userId, List.of());
        boolean wasSuperAdmin = currentRoleIds.contains(superAdminRole.id());
        boolean remainsSuperAdmin = normalizedIds.contains(superAdminRole.id());
        if (wasSuperAdmin && !remainsSuperAdmin && countSuperAdmins(snapshot) <= 1) {
            throw new IllegalArgumentException("至少需要保留一个超级管理员");
        }
        repository.replaceUserRoles(userId, List.copyOf(normalizedIds));
    }

    @Transactional
    public void ensureSuperAdmin() {
        RbacSnapshot snapshot = repository.loadSnapshot();
        if (snapshot.users().isEmpty() || countSuperAdmins(snapshot) > 0) {
            return;
        }
        RbacRole superAdminRole = snapshot.roles().stream()
                .filter(role -> ROLE_SUPER_ADMIN.equals(role.code()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少超级管理员角色"));
        Integer userId = snapshot.users().stream()
                .filter(user -> "admin".equals(user.username()))
                .map(user -> user.id())
                .findFirst()
                .orElse(snapshot.users().get(0).id());
        List<Integer> roleIds = new ArrayList<>(
                snapshot.userRoleIds().getOrDefault(userId, List.of()));
        if (!roleIds.contains(superAdminRole.id())) {
            roleIds.add(superAdminRole.id());
        }
        repository.replaceUserRoles(userId, roleIds);
    }

    private RbacOverviewResponse toResponse(RbacSnapshot snapshot) {
        Map<Integer, Integer> userCounts = new HashMap<>();
        snapshot.userRoleIds().values().forEach(roleIds ->
                roleIds.forEach(roleId -> userCounts.merge(roleId, 1, Integer::sum)));
        List<RbacRoleResponse> roles = snapshot.roles().stream()
                .map(role -> new RbacRoleResponse(
                        role.id(),
                        role.code(),
                        role.name(),
                        role.description(),
                        role.builtIn(),
                        userCounts.getOrDefault(role.id(), 0),
                        snapshot.rolePermissionIds().getOrDefault(role.id(), List.of())))
                .toList();

        Map<String, List<RbacPermissionResponse>> grouped = new LinkedHashMap<>();
        for (RbacPermission permission : snapshot.permissions()) {
            grouped.computeIfAbsent(permission.module(), key -> new ArrayList<>())
                    .add(new RbacPermissionResponse(
                            permission.id(),
                            permission.code(),
                            permission.name(),
                            permission.description()));
        }
        List<RbacPermissionGroupResponse> permissionGroups = grouped.entrySet().stream()
                .map(entry -> new RbacPermissionGroupResponse(entry.getKey(), entry.getValue()))
                .toList();

        Map<Integer, String> roleCodes = snapshot.roles().stream()
                .collect(Collectors.toMap(RbacRole::id, RbacRole::code));
        List<RbacUserResponse> users = snapshot.users().stream()
                .map(user -> {
                    List<Integer> roleIds = snapshot.userRoleIds()
                            .getOrDefault(user.id(), List.of());
                    List<String> assignedRoleCodes = roleIds.stream()
                            .map(roleCodes::get)
                            .filter(Objects::nonNull)
                            .toList();
                    return new RbacUserResponse(
                            user.id(), user.username(), user.nickname(),
                            roleIds, assignedRoleCodes);
                })
                .toList();
        return new RbacOverviewResponse(roles, permissionGroups, users);
    }

    private RbacRole findRole(List<RbacRole> roles, Integer roleId) {
        return roles.stream()
                .filter(role -> role.id().equals(roleId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("角色不存在"));
    }

    private long countSuperAdmins(RbacSnapshot snapshot) {
        Integer superAdminRoleId = snapshot.roles().stream()
                .filter(role -> ROLE_SUPER_ADMIN.equals(role.code()))
                .map(RbacRole::id)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少超级管理员角色"));
        return snapshot.userRoleIds().values().stream()
                .filter(roleIds -> roleIds.contains(superAdminRoleId))
                .count();
    }

    private Set<Integer> normalize(List<Integer> ids) {
        if (ids == null) {
            return new LinkedHashSet<>();
        }
        LinkedHashSet<Integer> normalized = new LinkedHashSet<>();
        ids.stream().filter(Objects::nonNull).forEach(normalized::add);
        return normalized;
    }
}
