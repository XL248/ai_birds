package com.eco.bird.rbac.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.eco.bird.rbac.domain.RbacPermission;
import com.eco.bird.rbac.domain.RbacPermissionDependency;
import com.eco.bird.rbac.domain.RbacRepository;
import com.eco.bird.rbac.domain.RbacRole;
import com.eco.bird.rbac.domain.RbacSnapshot;
import com.eco.bird.rbac.domain.RbacUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RbacServiceTest {
    @Mock
    private RbacRepository repository;

    private RbacService service;

    @BeforeEach
    void setUp() {
        service = new RbacService(
                repository,
                new ObjectMapper(),
                new RbacPermissionVersionStore());
    }

    @Test
    void updatesPermissionsForNonRootRoleWhileRootManagerRemains() {
        when(repository.loadSnapshot()).thenReturn(snapshot(
                List.of(role(1, "USER", false), role(3, "ROOT", true)),
                Map.of(1, List.of(), 3, List.of(12)),
                List.of(user(10, "observer"), user(11, "root")),
                Map.of(10, List.of(1), 11, List.of(3))));

        service.updateRolePermissions(1, List.of(10, 11));

        verify(repository).replaceRolePermissions(1, List.of(10, 11));
    }

    @Test
    void allowsManagePermissionOnCustomRole() {
        when(repository.loadSnapshot()).thenReturn(snapshot(
                List.of(role(1, "AUDITOR", false)),
                Map.of(1, List.of()),
                List.of(user(10, "observer")),
                Map.of(10, List.of(1))));

        service.updateRolePermissions(1, List.of(12));

        verify(repository).replaceRolePermissions(1, List.of(12));
    }

    @Test
    void expandsPermissionDependenciesBeforeSaving() {
        when(repository.loadSnapshot()).thenReturn(snapshot(
                List.of(role(1, "OBSERVER", false), role(3, "ROOT", true)),
                Map.of(1, List.of(), 3, List.of(12)),
                List.of(user(10, "observer"), user(11, "root")),
                Map.of(10, List.of(1), 11, List.of(3))));

        service.updateRolePermissions(1, List.of(11));

        verify(repository).replaceRolePermissions(1, List.of(11, 10));
    }

    @Test
    void keepsRootRoleImmutable() {
        when(repository.loadSnapshot()).thenReturn(snapshot(
                List.of(role(3, "ROOT", true)),
                Map.of(3, List.of(12)),
                List.of(user(10, "admin")),
                Map.of(10, List.of(3))));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateRolePermissions(3, List.of(10)));
    }

    @Test
    void preventsRemovingTheLastManager() {
        RbacSnapshot snapshot = snapshot(
                List.of(role(1, "USER", false), role(3, "ROOT", true)),
                Map.of(1, List.of(10), 3, List.of(12)),
                List.of(user(10, "admin")),
                Map.of(10, List.of(1, 3)));
        when(repository.loadSnapshot()).thenReturn(snapshot);

        assertThrows(IllegalArgumentException.class,
                () -> service.updateUserRoles(10, List.of(1)));
    }

    private RbacSnapshot snapshot(
            List<RbacRole> roles,
            Map<Integer, List<Integer>> rolePermissions,
            List<RbacUser> users,
            Map<Integer, List<Integer>> userRoles) {
        List<RbacPermission> permissions = List.of(
                new RbacPermission(10, "user.profile.read", "查看档案", "用户中心", "", true,
                        "ACTIVE", "LOW"),
                new RbacPermission(11, "social.checkin", "管理打卡", "观鸟记录", "", true,
                        "ACTIVE", "MEDIUM"),
                new RbacPermission(12, RbacService.PERMISSION_RBAC_MANAGE,
                        "管理权限", "权限管理", "", true, "ACTIVE", "HIGH"));
        return new RbacSnapshot(
                roles,
                permissions,
                List.of(),
                List.of(new RbacPermissionDependency(11, 10)),
                List.of(),
                users,
                rolePermissions,
                Map.of(),
                userRoles,
                Map.of(),
                Map.of());
    }

    private RbacRole role(Integer id, String code, boolean rootRole) {
        return new RbacRole(
                id, code, code, code, true, rootRole, false,
                "ACTIVE", rootRole ? "ALL" : "SELF");
    }

    private RbacUser user(Integer id, String username) {
        return new RbacUser(id, username, username, "", "ACTIVE");
    }
}
