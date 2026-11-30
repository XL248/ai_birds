package com.eco.bird.rbac.application;

import com.eco.bird.rbac.api.DepartmentCreateRequest;
import com.eco.bird.rbac.api.DepartmentUpdateRequest;
import com.eco.bird.rbac.api.PermissionCreateRequest;
import com.eco.bird.rbac.api.PermissionUpdateRequest;
import com.eco.bird.rbac.api.RbacAuditLogResponse;
import com.eco.bird.rbac.api.RbacDepartmentResponse;
import com.eco.bird.rbac.api.RbacOverviewResponse;
import com.eco.bird.rbac.api.RbacPermissionDependencyResponse;
import com.eco.bird.rbac.api.RbacPermissionGroupResponse;
import com.eco.bird.rbac.api.RbacPermissionPackageResponse;
import com.eco.bird.rbac.api.RbacPermissionResponse;
import com.eco.bird.rbac.api.RbacRoleResponse;
import com.eco.bird.rbac.api.RbacUserResponse;
import com.eco.bird.rbac.api.RoleCopyRequest;
import com.eco.bird.rbac.api.RoleDataScopeRequest;
import com.eco.bird.rbac.domain.EffectiveAuthorization;
import com.eco.bird.rbac.domain.RbacAuditLog;
import com.eco.bird.rbac.domain.RbacDepartment;
import com.eco.bird.rbac.domain.RbacOperator;
import com.eco.bird.rbac.domain.RbacPermission;
import com.eco.bird.rbac.domain.RbacPermissionDependency;
import com.eco.bird.rbac.domain.RbacPermissionPackage;
import com.eco.bird.rbac.domain.RbacRepository;
import com.eco.bird.rbac.domain.RbacRole;
import com.eco.bird.rbac.domain.RbacSnapshot;
import com.eco.bird.rbac.domain.RbacUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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
    private static final Pattern PERMISSION_CODE = Pattern.compile("[a-z][a-z0-9_.-]{2,99}");
    private static final Set<String> DATA_SCOPES = Set.of(
            "ALL", "DEPT_CUSTOM", "DEPT_ONLY", "DEPT_AND_CHILD", "SELF");
    private static final Set<String> RISK_LEVELS = Set.of("LOW", "MEDIUM", "HIGH");
    private static final RbacOperator SYSTEM_OPERATOR =
            new RbacOperator(null, "system", null);

    private final RbacRepository repository;
    private final ObjectMapper objectMapper;
    private final RbacPermissionVersionStore versionStore;

    public EffectiveAuthorization effectiveAuthorization(Integer userId) {
        return repository.findEffectiveAuthorization(userId);
    }

    @Transactional
    public void assignDefaultRole(Integer userId) {
        EffectiveAuthorization current = effectiveAuthorization(userId);
        if (current.roles().isEmpty()) {
            Integer userRoleId = repository.findDefaultRoleId();
            if (userRoleId == null) {
                throw new IllegalStateException("RBAC 默认角色不存在");
            }
            repository.replaceUserRoles(userId, List.of(userRoleId));
        }
        RbacSnapshot snapshot = repository.loadSnapshot();
        if (snapshot.userDepartmentIds().getOrDefault(userId, List.of()).isEmpty()) {
            Integer departmentId = repository.findDefaultDepartmentId();
            if (departmentId != null) {
                repository.replaceUserDepartments(userId, List.of(departmentId));
            }
        }
    }

    @Transactional(readOnly = true)
    public RbacOverviewResponse overview() {
        return toResponse(repository.loadSnapshot(), repository.findAuditLogs(30));
    }

    @Transactional(readOnly = true)
    public List<RbacAuditLogResponse> auditLogs(int limit) {
        int normalized = Math.max(1, Math.min(limit, 200));
        return repository.findAuditLogs(normalized).stream()
                .map(this::auditResponse)
                .toList();
    }

    @Transactional
    public void updateRolePermissions(Integer roleId, List<Integer> permissionIds) {
        updateRolePermissions(roleId, permissionIds, SYSTEM_OPERATOR);
    }

    @Transactional
    public void updateRolePermissions(
            Integer roleId,
            List<Integer> permissionIds,
            RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacRole role = findRole(snapshot.roles(), roleId);
        if (role.rootRole()) {
            throw new IllegalArgumentException("根角色固定拥有全部权限");
        }
        Set<Integer> expanded = expandPermissionDependencies(snapshot, normalize(permissionIds));
        validatePermissionIds(snapshot, expanded);
        Map<Integer, List<Integer>> rolePermissions = new HashMap<>(snapshot.rolePermissionIds());
        rolePermissions.put(roleId, List.copyOf(expanded));
        if (!hasPermissionManager(snapshot, rolePermissions, snapshot.userRoleIds())) {
            throw new IllegalArgumentException("至少需要保留一个可管理角色权限的账号");
        }
        List<Integer> before = snapshot.rolePermissionIds().getOrDefault(roleId, List.of());
        repository.replaceRolePermissions(roleId, List.copyOf(expanded));
        audit(operator, "ROLE", roleId, "ROLE_PERMISSIONS_UPDATE",
                Map.of("permissionIds", before),
                Map.of("permissionIds", List.copyOf(expanded)));
        markAuthorizationChanged();
    }

    @Transactional
    public void updateUserRoles(Integer userId, List<Integer> roleIds) {
        updateUserRoles(userId, roleIds, SYSTEM_OPERATOR);
    }

    @Transactional
    public void updateUserRoles(
            Integer userId,
            List<Integer> roleIds,
            RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        boolean userExists = snapshot.users().stream().anyMatch(user -> user.id().equals(userId));
        if (!userExists) {
            throw new IllegalArgumentException("用户不存在");
        }
        Set<Integer> normalized = normalize(roleIds);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("至少需要为用户分配一个角色");
        }
        Map<Integer, RbacRole> roleById = snapshot.roles().stream()
                .collect(Collectors.toMap(RbacRole::id, role -> role));
        if (!roleById.keySet().containsAll(normalized)) {
            throw new IllegalArgumentException("包含不存在的角色");
        }
        if (normalized.stream().anyMatch(id -> !"ACTIVE".equals(roleById.get(id).status()))) {
            throw new IllegalArgumentException("不能分配已停用的角色");
        }
        Map<Integer, List<Integer>> userRoles = new HashMap<>(snapshot.userRoleIds());
        userRoles.put(userId, List.copyOf(normalized));
        if (!hasPermissionManager(snapshot, snapshot.rolePermissionIds(), userRoles)) {
            throw new IllegalArgumentException("至少需要保留一个可管理角色权限的账号");
        }
        List<Integer> before = snapshot.userRoleIds().getOrDefault(userId, List.of());
        repository.replaceUserRoles(userId, List.copyOf(normalized));
        audit(operator, "USER", userId, "USER_ROLES_UPDATE",
                Map.of("roleIds", before),
                Map.of("roleIds", List.copyOf(normalized)));
        markAuthorizationChanged();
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
                .map(RbacUser::id)
                .findFirst()
                .orElse(snapshot.users().get(0).id());
        List<Integer> roleIds = new ArrayList<>(
                snapshot.userRoleIds().getOrDefault(userId, List.of()));
        if (!roleIds.contains(rootRole.id())) {
            roleIds.add(rootRole.id());
        }
        repository.replaceUserRoles(userId, roleIds);
        markAuthorizationChanged();
    }

    @Transactional
    public void createRole(String rawCode, String name, String description) {
        createRole(rawCode, name, description, SYSTEM_OPERATOR);
    }

    @Transactional
    public void createRole(
            String rawCode,
            String name,
            String description,
            RbacOperator operator) {
        String code = validateRoleCode(rawCode);
        validateRoleName(name);
        RbacSnapshot snapshot = repository.loadSnapshot();
        if (snapshot.roles().stream().anyMatch(role -> role.code().equalsIgnoreCase(code))) {
            throw new IllegalArgumentException("角色编码已存在");
        }
        Integer roleId = repository.createRole(code, name.trim(), trim(description, 500));
        audit(operator, "ROLE", roleId, "ROLE_CREATE", null,
                Map.of("code", code, "name", name.trim()));
        markAuthorizationChanged();
    }

    @Transactional
    public void copyRole(Integer sourceRoleId, RoleCopyRequest request, RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacRole source = findRole(snapshot.roles(), sourceRoleId);
        String code = validateRoleCode(request.code());
        validateRoleName(request.name());
        if (snapshot.roles().stream().anyMatch(role -> role.code().equalsIgnoreCase(code))) {
            throw new IllegalArgumentException("角色编码已存在");
        }
        Integer roleId = repository.createRole(
                code, request.name().trim(), trim(request.description(), 500));
        if (Boolean.TRUE.equals(request.copyPermissions())) {
            Set<Integer> permissionIds = new LinkedHashSet<>(
                    snapshot.rolePermissionIds().getOrDefault(source.id(), List.of()));
            permissionIds = expandPermissionDependencies(snapshot, permissionIds);
            repository.replaceRolePermissions(roleId, List.copyOf(permissionIds));
        }
        List<Integer> memberIds = List.of();
        if (Boolean.TRUE.equals(request.copyMembers())) {
            memberIds = repository.findUserIdsByRole(source.id());
            repository.assignUsersToRole(roleId, memberIds);
        }
        audit(operator, "ROLE", roleId, "ROLE_COPY",
                Map.of("sourceRoleId", source.id()),
                Map.of(
                        "code", code,
                        "copyPermissions", Boolean.TRUE.equals(request.copyPermissions()),
                        "copyMembers", Boolean.TRUE.equals(request.copyMembers()),
                        "memberCount", memberIds.size()));
        markAuthorizationChanged();
    }

    @Transactional
    public void updateRole(Integer roleId, String name, String description) {
        updateRole(roleId, name, description, SYSTEM_OPERATOR);
    }

    @Transactional
    public void updateRole(
            Integer roleId,
            String name,
            String description,
            RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacRole role = findRole(snapshot.roles(), roleId);
        validateRoleName(name);
        repository.updateRole(roleId, name.trim(), trim(description, 500));
        audit(operator, "ROLE", roleId, "ROLE_UPDATE",
                Map.of("name", role.name(), "description", Objects.toString(role.description(), "")),
                Map.of("name", name.trim(), "description", trim(description, 500)));
        markAuthorizationChanged();
    }

    @Transactional
    public void updateRoleStatus(Integer roleId, String rawStatus, RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacRole role = findRole(snapshot.roles(), roleId);
        if (role.builtIn() || role.rootRole() || role.defaultRole()) {
            throw new IllegalArgumentException("内置、根角色或默认角色不能停用");
        }
        String status = normalizeStatus(rawStatus);
        if (!Set.of("ACTIVE", "DISABLED").contains(status)) {
            throw new IllegalArgumentException("角色状态只能是 ACTIVE 或 DISABLED");
        }
        Map<Integer, RbacRole> roleById = snapshot.roles().stream()
                .collect(Collectors.toMap(RbacRole::id, item -> item));
        roleById.put(roleId, new RbacRole(
                role.id(), role.code(), role.name(), role.description(), role.builtIn(),
                role.rootRole(), role.defaultRole(), status, role.dataScope()));
        if ("DISABLED".equals(status)
                && !hasPermissionManager(snapshot, snapshot.rolePermissionIds(),
                        snapshot.userRoleIds(), roleById)) {
            throw new IllegalArgumentException("不能停用最后一个权限管理角色");
        }
        repository.updateRoleStatus(roleId, status);
        audit(operator, "ROLE", roleId, "ROLE_STATUS_UPDATE",
                Map.of("status", role.status()), Map.of("status", status));
        markAuthorizationChanged();
    }

    @Transactional
    public void updateRoleDataScope(
            Integer roleId,
            RoleDataScopeRequest request,
            RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacRole role = findRole(snapshot.roles(), roleId);
        if (role.rootRole()) {
            throw new IllegalArgumentException("根角色固定拥有全部数据权限");
        }
        String dataScope = normalizeStatus(request.dataScope());
        if (!DATA_SCOPES.contains(dataScope)) {
            throw new IllegalArgumentException("数据范围不合法");
        }
        Set<Integer> departmentIds = normalize(request.departmentIds());
        Set<Integer> available = snapshot.departments().stream()
                .filter(department -> "ACTIVE".equals(department.status()))
                .map(RbacDepartment::id)
                .collect(Collectors.toSet());
        if (!available.containsAll(departmentIds)) {
            throw new IllegalArgumentException("包含不存在或已停用的部门");
        }
        if (!"DEPT_CUSTOM".equals(dataScope)) {
            departmentIds = Set.of();
        }
        repository.replaceRoleDataScope(roleId, dataScope, List.copyOf(departmentIds));
        audit(operator, "ROLE", roleId, "ROLE_DATA_SCOPE_UPDATE",
                Map.of(
                        "dataScope", role.dataScope(),
                        "departmentIds", snapshot.roleDataScopeDepartmentIds()
                                .getOrDefault(roleId, List.of())),
                Map.of("dataScope", dataScope, "departmentIds", List.copyOf(departmentIds)));
        markAuthorizationChanged();
    }

    @Transactional
    public void deleteRole(Integer roleId, RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacRole role = findRole(snapshot.roles(), roleId);
        if (role.builtIn() || role.rootRole() || role.defaultRole()) {
            throw new IllegalArgumentException("内置、根角色或默认角色不能删除");
        }
        if (repository.countRoleUsers(roleId) > 0) {
            throw new IllegalArgumentException("仍有用户使用该角色，不能删除");
        }
        repository.deleteRole(roleId);
        audit(operator, "ROLE", roleId, "ROLE_DELETE",
                Map.of("code", role.code(), "name", role.name()),
                Map.of("status", "DELETED"));
        markAuthorizationChanged();
    }

    @Transactional
    public void createPermission(PermissionCreateRequest request, RbacOperator operator) {
        String code = request.code() == null ? "" : request.code().strip();
        if (!PERMISSION_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("权限编码格式不正确");
        }
        validatePermissionName(request.name(), request.module());
        String riskLevel = normalizeRisk(request.riskLevel());
        RbacSnapshot snapshot = repository.loadSnapshot();
        if (snapshot.permissions().stream()
                .anyMatch(permission -> permission.code().equalsIgnoreCase(code))) {
            throw new IllegalArgumentException("权限编码已存在");
        }
        int sortOrder = snapshot.permissions().stream()
                .mapToInt(RbacPermission::id)
                .max()
                .orElse(0) + 10;
        Integer permissionId = repository.createPermission(
                code, request.name().trim(), request.module().trim(),
                trim(request.description(), 500), sortOrder, riskLevel);
        repository.syncRootPermissions();
        audit(operator, "PERMISSION", permissionId, "PERMISSION_CREATE", null,
                Map.of("code", code, "name", request.name().trim(), "riskLevel", riskLevel));
        markAuthorizationChanged();
    }

    @Transactional
    public void updatePermission(
            Integer permissionId,
            PermissionUpdateRequest request,
            RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacPermission permission = findPermission(snapshot, permissionId);
        validatePermissionName(request.name(), request.module());
        String riskLevel = normalizeRisk(request.riskLevel());
        repository.updatePermission(
                permissionId,
                request.name().trim(),
                request.module().trim(),
                trim(request.description(), 500),
                riskLevel);
        audit(operator, "PERMISSION", permissionId, "PERMISSION_UPDATE",
                Map.of("name", permission.name(), "module", permission.module(),
                        "riskLevel", permission.riskLevel()),
                Map.of("name", request.name().trim(), "module", request.module().trim(),
                        "riskLevel", riskLevel));
        markAuthorizationChanged();
    }

    @Transactional
    public void deletePermission(Integer permissionId, RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacPermission permission = findPermission(snapshot, permissionId);
        if (permission.builtIn()) {
            throw new IllegalArgumentException("内置权限不能删除");
        }
        Set<Integer> rootRoleIds = snapshot.roles().stream()
                .filter(RbacRole::rootRole)
                .map(RbacRole::id)
                .collect(Collectors.toSet());
        boolean assignedToNonRoot = snapshot.rolePermissionIds().entrySet().stream()
                .filter(entry -> !rootRoleIds.contains(entry.getKey()))
                .anyMatch(entry -> entry.getValue().contains(permissionId));
        if (assignedToNonRoot) {
            throw new IllegalArgumentException("权限已分配给角色，不能删除");
        }
        repository.deletePermission(permissionId);
        audit(operator, "PERMISSION", permissionId, "PERMISSION_DELETE",
                Map.of("code", permission.code(), "name", permission.name()), null);
        markAuthorizationChanged();
    }

    @Transactional
    public void createDepartment(DepartmentCreateRequest request, RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        String code = validateRoleCode(request.code());
        String name = requireDepartmentName(request.name());
        Integer parentId = validateDepartmentParent(snapshot, request.parentId(), null);
        if (snapshot.departments().stream().anyMatch(item -> item.code().equalsIgnoreCase(code))) {
            throw new IllegalArgumentException("部门编码已存在");
        }
        Integer departmentId = repository.createDepartment(
                parentId,
                code,
                name,
                request.leaderUserId(),
                request.sortOrder() == null ? 0 : request.sortOrder());
        Map<String, Object> departmentSnapshot = new LinkedHashMap<>();
        departmentSnapshot.put("code", code);
        departmentSnapshot.put("name", name);
        departmentSnapshot.put("parentId", parentId);
        audit(operator, "DEPARTMENT", departmentId, "DEPARTMENT_CREATE", null,
                departmentSnapshot);
        markAuthorizationChanged();
    }

    @Transactional
    public void updateDepartment(
            Integer departmentId,
            DepartmentUpdateRequest request,
            RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacDepartment department = findDepartment(snapshot, departmentId);
        Integer parentId = validateDepartmentParent(snapshot, request.parentId(), departmentId);
        String name = requireDepartmentName(request.name());
        String status = request.status() == null
                ? department.status()
                : normalizeStatus(request.status());
        if (!Set.of("ACTIVE", "DISABLED").contains(status)) {
            throw new IllegalArgumentException("部门状态只能是 ACTIVE 或 DISABLED");
        }
        if (department.defaultDepartment() && !"ACTIVE".equals(status)) {
            throw new IllegalArgumentException("默认部门不能停用");
        }
        repository.updateDepartment(
                departmentId,
                parentId,
                name,
                request.leaderUserId(),
                status,
                request.sortOrder() == null ? department.sortOrder() : request.sortOrder());
        audit(operator, "DEPARTMENT", departmentId, "DEPARTMENT_UPDATE",
                Map.of("name", department.name(), "status", department.status()),
                Map.of("name", name, "status", status));
        markAuthorizationChanged();
    }

    @Transactional
    public void deleteDepartment(Integer departmentId, RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacDepartment department = findDepartment(snapshot, departmentId);
        if (department.defaultDepartment()) {
            throw new IllegalArgumentException("默认部门不能删除");
        }
        if (repository.countActiveDepartmentChildren(departmentId) > 0) {
            throw new IllegalArgumentException("请先删除或迁移子部门");
        }
        repository.deleteDepartment(departmentId);
        audit(operator, "DEPARTMENT", departmentId, "DEPARTMENT_DELETE",
                Map.of("code", department.code(), "name", department.name()), null);
        markAuthorizationChanged();
    }

    @Transactional
    public void updateDepartmentMembers(
            Integer departmentId,
            List<Integer> userIds,
            RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        findDepartment(snapshot, departmentId);
        Set<Integer> normalized = normalize(userIds);
        Set<Integer> available = snapshot.users().stream()
                .map(RbacUser::id)
                .collect(Collectors.toSet());
        if (!available.containsAll(normalized)) {
            throw new IllegalArgumentException("包含不存在的用户");
        }
        List<Integer> before = snapshot.userDepartmentIds().entrySet().stream()
                .filter(entry -> entry.getValue().contains(departmentId))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
        repository.replaceDepartmentMembers(departmentId, List.copyOf(normalized));
        audit(operator, "DEPARTMENT", departmentId, "DEPARTMENT_MEMBERS_UPDATE",
                Map.of("userIds", before), Map.of("userIds", List.copyOf(normalized)));
        markAuthorizationChanged();
    }

    @Transactional
    public void updateUserDepartments(
            Integer userId,
            List<Integer> departmentIds,
            RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        if (snapshot.users().stream().noneMatch(user -> user.id().equals(userId))) {
            throw new IllegalArgumentException("用户不存在");
        }
        Set<Integer> normalized = normalize(departmentIds);
        Set<Integer> available = snapshot.departments().stream()
                .filter(department -> "ACTIVE".equals(department.status()))
                .map(RbacDepartment::id)
                .collect(Collectors.toSet());
        if (!available.containsAll(normalized)) {
            throw new IllegalArgumentException("包含不存在或已停用的部门");
        }
        List<Integer> before = snapshot.userDepartmentIds().getOrDefault(userId, List.of());
        repository.replaceUserDepartments(userId, List.copyOf(normalized));
        audit(operator, "USER", userId, "USER_DEPARTMENTS_UPDATE",
                Map.of("departmentIds", before),
                Map.of("departmentIds", List.copyOf(normalized)));
        markAuthorizationChanged();
    }

    @Transactional
    public void updateUserStatus(Integer userId, String rawStatus, RbacOperator operator) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        RbacUser user = snapshot.users().stream()
                .filter(item -> item.id().equals(userId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("用户不存在"));
        String status = normalizeStatus(rawStatus);
        if (!Set.of("ACTIVE", "DISABLED").contains(status)) {
            throw new IllegalArgumentException("用户状态只能是 ACTIVE 或 DISABLED");
        }
        if ("DISABLED".equals(status)) {
            RbacRole rootRole = snapshot.roles().stream()
                    .filter(RbacRole::rootRole)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("缺少根角色"));
            boolean isRootUser = snapshot.userRoleIds()
                    .getOrDefault(userId, List.of())
                    .contains(rootRole.id());
            long activeRootUsers = snapshot.users().stream()
                    .filter(item -> "ACTIVE".equals(item.status()))
                    .filter(item -> snapshot.userRoleIds()
                            .getOrDefault(item.id(), List.of())
                            .contains(rootRole.id()))
                    .count();
            if (isRootUser && activeRootUsers <= 1) {
                throw new IllegalArgumentException("至少需要保留一个启用的根角色用户");
            }
        }
        repository.updateUserStatus(userId, status);
        audit(operator, "USER", userId, "USER_STATUS_UPDATE",
                Map.of("status", user.status()), Map.of("status", status));
        markAuthorizationChanged();
    }

    private RbacOverviewResponse toResponse(
            RbacSnapshot snapshot,
            List<RbacAuditLog> auditLogs) {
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
                        role.status(),
                        role.dataScope(),
                        userCounts.getOrDefault(role.id(), 0),
                        snapshot.rolePermissionIds().getOrDefault(role.id(), List.of()),
                        snapshot.roleDataScopeDepartmentIds().getOrDefault(role.id(), List.of())))
                .toList();

        Map<String, List<RbacPermissionResponse>> grouped = new LinkedHashMap<>();
        for (RbacPermission permission : snapshot.permissions()) {
            grouped.computeIfAbsent(permission.module(), key -> new ArrayList<>())
                    .add(permissionResponse(permission));
        }
        List<RbacPermissionGroupResponse> groups = grouped.entrySet().stream()
                .map(entry -> new RbacPermissionGroupResponse(entry.getKey(), entry.getValue()))
                .toList();
        List<RbacPermissionPackageResponse> packages = snapshot.permissionPackages().stream()
                .map(item -> new RbacPermissionPackageResponse(
                        item.id(),
                        item.code(),
                        item.name(),
                        item.description(),
                        snapshot.packagePermissionIds().getOrDefault(item.id(), List.of())))
                .toList();
        List<RbacPermissionDependencyResponse> dependencies =
                snapshot.permissionDependencies().stream()
                        .map(item -> new RbacPermissionDependencyResponse(
                                item.permissionId(), item.requiredPermissionId()))
                        .toList();
        List<RbacDepartmentResponse> departments = snapshot.departments().stream()
                .map(department -> departmentResponse(department, snapshot))
                .toList();

        Map<Integer, String> roleCodes = snapshot.roles().stream()
                .collect(Collectors.toMap(RbacRole::id, RbacRole::code));
        List<RbacUserResponse> users = snapshot.users().stream()
                .map(user -> {
                    List<Integer> roleIds = snapshot.userRoleIds()
                            .getOrDefault(user.id(), List.of());
                    List<String> codes = roleIds.stream()
                            .map(roleCodes::get)
                            .filter(Objects::nonNull)
                            .toList();
                    return new RbacUserResponse(
                            user.id(),
                            user.username(),
                            user.nickname(),
                            user.email(),
                            user.status(),
                            roleIds,
                            codes,
                            snapshot.userDepartmentIds().getOrDefault(user.id(), List.of()));
                })
                .toList();
        return new RbacOverviewResponse(
                roles,
                groups,
                packages,
                dependencies,
                departments,
                users,
                auditLogs.stream().map(this::auditResponse).toList());
    }

    private RbacDepartmentResponse departmentResponse(
            RbacDepartment department,
            RbacSnapshot snapshot) {
        List<Integer> members = snapshot.userDepartmentIds().entrySet().stream()
                .filter(entry -> entry.getValue().contains(department.id()))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
        return new RbacDepartmentResponse(
                department.id(),
                department.parentId(),
                department.code(),
                department.name(),
                department.leaderUserId(),
                department.status(),
                department.defaultDepartment(),
                department.sortOrder(),
                members);
    }

    private RbacPermissionResponse permissionResponse(RbacPermission permission) {
        return new RbacPermissionResponse(
                permission.id(),
                permission.code(),
                permission.name(),
                permission.description(),
                permission.builtIn(),
                permission.status(),
                permission.riskLevel());
    }

    private RbacAuditLogResponse auditResponse(RbacAuditLog log) {
        return new RbacAuditLogResponse(
                log.id(),
                log.operatorId(),
                log.operatorName(),
                log.targetType(),
                log.targetId(),
                log.action(),
                log.beforeValue(),
                log.afterValue(),
                log.clientIp(),
                log.createdAt());
    }

    private RbacRole findRole(List<RbacRole> roles, Integer roleId) {
        return roles.stream()
                .filter(role -> role.id().equals(roleId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("角色不存在"));
    }

    private RbacPermission findPermission(RbacSnapshot snapshot, Integer permissionId) {
        return snapshot.permissions().stream()
                .filter(permission -> permission.id().equals(permissionId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("权限不存在"));
    }

    private RbacDepartment findDepartment(RbacSnapshot snapshot, Integer departmentId) {
        return snapshot.departments().stream()
                .filter(department -> department.id().equals(departmentId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("部门不存在"));
    }

    private Integer validateDepartmentParent(
            RbacSnapshot snapshot,
            Integer parentId,
            Integer departmentId) {
        if (parentId == null) {
            return null;
        }
        RbacDepartment parent = findDepartment(snapshot, parentId);
        if ("DELETED".equals(parent.status())) {
            throw new IllegalArgumentException("父部门不存在");
        }
        if (departmentId == null) {
            return parentId;
        }
        if (departmentId.equals(parentId)) {
            throw new IllegalArgumentException("部门不能作为自己的上级");
        }
        Set<Integer> visited = new LinkedHashSet<>();
        Integer current = parent.parentId();
        while (current != null && visited.add(current)) {
            if (current.equals(departmentId)) {
                throw new IllegalArgumentException("不能形成部门循环层级");
            }
            current = findDepartment(snapshot, current).parentId();
        }
        return parentId;
    }

    private boolean hasPermissionManager(
            RbacSnapshot snapshot,
            Map<Integer, List<Integer>> rolePermissions,
            Map<Integer, List<Integer>> userRoles) {
        return hasPermissionManager(snapshot, rolePermissions, userRoles,
                snapshot.roles().stream().collect(Collectors.toMap(RbacRole::id, role -> role)));
    }

    private boolean hasPermissionManager(
            RbacSnapshot snapshot,
            Map<Integer, List<Integer>> rolePermissions,
            Map<Integer, List<Integer>> userRoles,
            Map<Integer, RbacRole> roleById) {
        Integer manageId = snapshot.permissions().stream()
                .filter(permission -> PERMISSION_RBAC_MANAGE.equals(permission.code()))
                .map(RbacPermission::id)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少权限管理权限点"));
        Set<Integer> activeUsers = snapshot.users().stream()
                .filter(user -> "ACTIVE".equals(user.status()))
                .map(RbacUser::id)
                .collect(Collectors.toSet());
        return userRoles.entrySet().stream()
                .filter(entry -> activeUsers.contains(entry.getKey()))
                .flatMap(entry -> entry.getValue().stream())
                .anyMatch(roleId -> {
                    RbacRole role = roleById.get(roleId);
                    return role != null
                            && "ACTIVE".equals(role.status())
                            && (role.rootRole()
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

    private Set<Integer> expandPermissionDependencies(
            RbacSnapshot snapshot,
            Set<Integer> permissionIds) {
        Set<Integer> expanded = new LinkedHashSet<>(permissionIds);
        Map<Integer, List<Integer>> dependencies = snapshot.permissionDependencies().stream()
                .collect(Collectors.groupingBy(
                        RbacPermissionDependency::permissionId,
                        Collectors.mapping(
                                RbacPermissionDependency::requiredPermissionId,
                                Collectors.toList())));
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Integer permissionId : List.copyOf(expanded)) {
                for (Integer requiredId : dependencies.getOrDefault(permissionId, List.of())) {
                    if (expanded.add(requiredId)) {
                        changed = true;
                    }
                }
            }
        }
        return expanded;
    }

    private void validatePermissionIds(RbacSnapshot snapshot, Set<Integer> permissionIds) {
        Set<Integer> available = snapshot.permissions().stream()
                .filter(permission -> "ACTIVE".equals(permission.status()))
                .map(RbacPermission::id)
                .collect(Collectors.toSet());
        if (!available.containsAll(permissionIds)) {
            throw new IllegalArgumentException("包含不存在或已停用的权限");
        }
    }

    private String validateRoleCode(String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.ROOT);
        if (!ROLE_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("编码需为2-50位大写字母、数字或下划线");
        }
        return code;
    }

    private void validateRoleName(String name) {
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("名称需为1-100个字符");
        }
    }

    private void validatePermissionName(String name, String module) {
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("权限名称需为1-100个字符");
        }
        if (module == null || module.isBlank() || module.length() > 100) {
            throw new IllegalArgumentException("权限分组需为1-100个字符");
        }
    }

    private String requireDepartmentName(String name) {
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("部门名称需为1-100个字符");
        }
        return name.trim();
    }

    private String normalizeStatus(String value) {
        return value == null ? "" : value.strip().toUpperCase(Locale.ROOT);
    }

    private String normalizeRisk(String value) {
        String risk = value == null || value.isBlank()
                ? "LOW"
                : value.strip().toUpperCase(Locale.ROOT);
        if (!RISK_LEVELS.contains(risk)) {
            throw new IllegalArgumentException("风险级别只能是 LOW、MEDIUM 或 HIGH");
        }
        return risk;
    }

    private Set<Integer> normalize(List<Integer> ids) {
        if (ids == null) {
            return new LinkedHashSet<>();
        }
        return ids.stream().filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private String trim(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }

    private void audit(
            RbacOperator operator,
            String targetType,
            Integer targetId,
            String action,
            Object before,
            Object after) {
        repository.appendAuditLog(new RbacAuditLog(
                null,
                operator.id(),
                operator.username(),
                targetType,
                targetId,
                action,
                toJson(before),
                toJson(after),
                operator.clientIp(),
                null));
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("审计数据序列化失败", exception);
        }
    }

    private void markAuthorizationChanged() {
        versionStore.bump();
    }
}
