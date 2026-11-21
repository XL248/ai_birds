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
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RbacService {
    public static final String PERMISSION_ADMIN_CONSOLE = "admin.console.access";
    public static final String PERMISSION_RBAC_MANAGE = "admin.rbac.manage";
    private static final Pattern ROLE_CODE = Pattern.compile("[A-Z][A-Z0-9_]{1,49}");
    private static final Pattern PERMISSION_CODE =
            Pattern.compile("[a-z][a-z0-9_.-]{2,99}");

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
        Integer userRoleId = repository.findDefaultRoleId();
        if (userRoleId == null) {
            throw new IllegalStateException("RBAC 默认角色不存在");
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
        if (role.rootRole()) {
            throw new IllegalArgumentException("根角色固定拥有全部权限");
        }

        Set<Integer> normalizedIds = normalize(permissionIds);
        Set<Integer> availableIds = snapshot.permissions().stream()
                .map(RbacPermission::id)
                .collect(Collectors.toSet());
        if (!availableIds.containsAll(normalizedIds)) {
            throw new IllegalArgumentException("包含不存在的权限");
        }

        Map<Integer, List<Integer>> rolePermissions = new HashMap<>(snapshot.rolePermissionIds());
        rolePermissions.put(roleId, List.copyOf(normalizedIds));
        if (!hasPermissionManager(snapshot, rolePermissions, snapshot.userRoleIds())) {
            throw new IllegalArgumentException("至少需要保留一个可管理角色权限的账号");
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

        Map<Integer, List<Integer>> userRoles = new HashMap<>(snapshot.userRoleIds());
        userRoles.put(userId, List.copyOf(normalizedIds));
        if (!hasPermissionManager(snapshot, snapshot.rolePermissionIds(), userRoles)) {
            throw new IllegalArgumentException("至少需要保留一个可管理角色权限的账号");
        }
        repository.replaceUserRoles(userId, List.copyOf(normalizedIds));
    }

    @Transactional
    public void ensureRootRoleAssigned() {
        RbacSnapshot snapshot = repository.loadSnapshot();
        if (snapshot.users().isEmpty() || countRootRoleUsers(snapshot) > 0) {
            return;
        }
        RbacRole rootRole = snapshot.roles().stream()
                .filter(RbacRole::rootRole)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少根角色"));
        Integer userId = snapshot.users().stream()
                .filter(user -> "admin".equals(user.username()))
                .map(user -> user.id())
                .findFirst()
                .orElse(snapshot.users().get(0).id());
        List<Integer> roleIds = new ArrayList<>(
                snapshot.userRoleIds().getOrDefault(userId, List.of()));
        if (!roleIds.contains(rootRole.id())) {
            roleIds.add(rootRole.id());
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
                        role.rootRole(),
                        role.defaultRole(),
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
                            permission.description(),
                            permission.builtIn()));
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

    @Transactional
    public void createRole(String rawCode, String name, String description) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase();
        if (!ROLE_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("角色编码需为2-50位大写字母、数字或下划线");
        }
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("角色名称需为1-100个字符");
        }
        RbacSnapshot snapshot = repository.loadSnapshot();
        if (snapshot.roles().stream().anyMatch(role -> role.code().equalsIgnoreCase(code))) {
            throw new IllegalArgumentException("角色编码已存在");
        }
        repository.createRole(code, name.trim(), trim(description, 500));
    }

    @Transactional
    public void updateRole(Integer roleId, String name, String description) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        findRole(snapshot.roles(), roleId);
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("角色名称需为1-100个字符");
        }
        repository.updateRole(roleId, name.trim(), trim(description, 500));
    }

    @Transactional
    public void deleteRole(Integer roleId) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacRole role = findRole(snapshot.roles(), roleId);
        if (role.builtIn() || role.rootRole() || role.defaultRole()) {
            throw new IllegalArgumentException("内置、根角色或默认角色不能删除");
        }
        if (repository.countRoleUsers(roleId) > 0) {
            throw new IllegalArgumentException("仍有用户使用该角色，不能删除");
        }
        repository.deleteRole(roleId);
    }

    @Transactional
    public void createPermission(
            String rawCode, String name, String module, String description) {
        String code = rawCode == null ? "" : rawCode.trim();
        if (!PERMISSION_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("权限编码格式不正确");
        }
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("权限名称需为1-100个字符");
        }
        if (module == null || module.isBlank() || module.length() > 100) {
            throw new IllegalArgumentException("权限分组需为1-100个字符");
        }
        RbacSnapshot snapshot = repository.loadSnapshot();
        if (snapshot.permissions().stream()
                .anyMatch(permission -> permission.code().equalsIgnoreCase(code))) {
            throw new IllegalArgumentException("权限编码已存在");
        }
        int sortOrder = snapshot.permissions().stream()
                .mapToInt(permission -> permission.id())
                .max()
                .orElse(0) + 10;
        repository.createPermission(
                code, name.trim(), module.trim(), trim(description, 500), sortOrder);
        repository.syncRootPermissions();
    }

    @Transactional
    public void updatePermission(
            Integer permissionId, String name, String module, String description) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        snapshot.permissions().stream()
                .filter(permission -> permission.id().equals(permissionId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("权限不存在"));
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("权限名称需为1-100个字符");
        }
        if (module == null || module.isBlank() || module.length() > 100) {
            throw new IllegalArgumentException("权限分组需为1-100个字符");
        }
        repository.updatePermission(
                permissionId, name.trim(), module.trim(), trim(description, 500));
    }

    @Transactional
    public void deletePermission(Integer permissionId) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacPermission permission = snapshot.permissions().stream()
                .filter(item -> item.id().equals(permissionId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("权限不存在"));
        if (permission.builtIn()) {
            throw new IllegalArgumentException("内置权限不能删除");
        }
        Set<Integer> rootRoleIds = snapshot.roles().stream()
                .filter(RbacRole::rootRole)
                .map(RbacRole::id)
                .collect(Collectors.toSet());
        boolean assignedToNonRootRole = snapshot.rolePermissionIds().entrySet().stream()
                .filter(entry -> !rootRoleIds.contains(entry.getKey()))
                .anyMatch(entry -> entry.getValue().contains(permissionId));
        if (assignedToNonRootRole) {
            throw new IllegalArgumentException("权限已分配给角色，不能删除");
        }
        repository.deletePermission(permissionId);
    }

    private boolean hasPermissionManager(
            RbacSnapshot snapshot,
            Map<Integer, List<Integer>> rolePermissions,
            Map<Integer, List<Integer>> userRoles) {
        Integer manageId = snapshot.permissions().stream()
                .filter(permission -> PERMISSION_RBAC_MANAGE.equals(permission.code()))
                .map(RbacPermission::id)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少权限管理权限点"));
        Map<Integer, RbacRole> roleById = snapshot.roles().stream()
                .collect(Collectors.toMap(RbacRole::id, role -> role));
        return userRoles.values().stream()
                .flatMap(List::stream)
                .anyMatch(roleId -> {
                    RbacRole role = roleById.get(roleId);
                    return role != null && (role.rootRole()
                            || rolePermissions.getOrDefault(roleId, List.of()).contains(manageId));
                });
    }

    private long countRootRoleUsers(RbacSnapshot snapshot) {
        Integer rootRoleId = snapshot.roles().stream()
                .filter(RbacRole::rootRole)
                .map(RbacRole::id)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少根角色"));
        return snapshot.userRoleIds().values().stream()
                .filter(roleIds -> roleIds.contains(rootRoleId))
                .count();
    }

    private String trim(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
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
