package com.eco.bird.rbac.application;

import com.eco.bird.rbac.domain.RbacDataScope;
import com.eco.bird.rbac.domain.RbacDepartment;
import com.eco.bird.rbac.domain.RbacRepository;
import com.eco.bird.rbac.domain.RbacRole;
import com.eco.bird.rbac.domain.RbacSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RbacDataScopeService {
    private final RbacRepository repository;

    public RbacDataScope resolve(Integer userId) {
        RbacSnapshot snapshot = repository.loadSnapshot();
        Set<Integer> userDepartments = new LinkedHashSet<>(
                snapshot.userDepartmentIds().getOrDefault(userId, List.of()));
        Set<Integer> allowedDepartments = new LinkedHashSet<>();
        Map<Integer, RbacRole> roleById = snapshot.roles().stream()
                .collect(Collectors.toMap(RbacRole::id, role -> role));
        boolean allData = false;
        boolean selfAllowed = false;
        for (Integer roleId : snapshot.userRoleIds().getOrDefault(userId, List.of())) {
            RbacRole role = roleById.get(roleId);
            if (role == null || !"ACTIVE".equals(role.status())) {
                continue;
            }
            switch (role.dataScope()) {
                case "ALL" -> allData = true;
                case "SELF" -> selfAllowed = true;
                case "DEPT_ONLY" -> allowedDepartments.addAll(userDepartments);
                case "DEPT_AND_CHILD" -> userDepartments.forEach(departmentId ->
                        allowedDepartments.addAll(
                                departmentAndDescendants(snapshot.departments(), departmentId)));
                case "DEPT_CUSTOM" -> allowedDepartments.addAll(
                        snapshot.roleDataScopeDepartmentIds().getOrDefault(roleId, List.of()));
                default -> {
                    // Unknown scopes grant no data access.
                }
            }
        }
        if (allData) {
            return new RbacDataScope(true, true, Set.of());
        }
        return new RbacDataScope(false, selfAllowed, allowedDepartments);
    }

    public boolean canAccess(Integer userId, Integer ownerId, Integer departmentId) {
        RbacDataScope scope = resolve(userId);
        if (scope.allData()) {
            return true;
        }
        if (scope.selfAllowed() && userId.equals(ownerId)) {
            return true;
        }
        return departmentId != null && scope.departmentIds().contains(departmentId);
    }

    public Integer primaryDepartmentId(Integer userId) {
        return repository.loadSnapshot().userDepartmentIds()
                .getOrDefault(userId, List.of())
                .stream()
                .findFirst()
                .orElse(null);
    }

    private Set<Integer> departmentAndDescendants(
            List<RbacDepartment> departments,
            Integer departmentId) {
        Set<Integer> result = new LinkedHashSet<>();
        collect(departments, departmentId, result);
        return result;
    }

    private void collect(
            List<RbacDepartment> departments,
            Integer departmentId,
            Set<Integer> result) {
        if (!result.add(departmentId)) {
            return;
        }
        departments.stream()
                .filter(department -> departmentId.equals(department.parentId()))
                .forEach(department -> collect(departments, department.id(), result));
    }
}
