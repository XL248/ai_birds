package com.eco.bird.rbac.application;

import com.eco.bird.rbac.domain.RbacPermission;
import com.eco.bird.rbac.domain.RbacRepository;
import com.eco.bird.rbac.domain.RbacRole;
import com.eco.bird.rbac.domain.RbacSnapshot;
import com.eco.bird.rbac.domain.RbacUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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

    @InjectMocks
    private RbacService service;

    @Test
    void updatesPermissionsForNonSuperRole() {
        when(repository.loadSnapshot()).thenReturn(snapshot(
                List.of(role(1, "USER")),
                Map.of(1, List.of()),
                List.of(user(10, "observer")),
                Map.of(10, List.of(1))));

        service.updateRolePermissions(1, List.of(10, 11));

        verify(repository).replaceRolePermissions(1, List.of(10, 11));
    }

    @Test
    void rejectsPermissionManagementForRegularRole() {
        when(repository.loadSnapshot()).thenReturn(snapshot(
                List.of(role(1, "USER")),
                Map.of(1, List.of()),
                List.of(user(10, "observer")),
                Map.of(10, List.of(1))));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateRolePermissions(1, List.of(12)));
    }

    @Test
    void keepsSuperAdminRoleImmutable() {
        when(repository.loadSnapshot()).thenReturn(snapshot(
                List.of(role(3, "SUPER_ADMIN")),
                Map.of(3, List.of(12)),
                List.of(user(10, "admin")),
                Map.of(10, List.of(3))));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateRolePermissions(3, List.of(10)));
    }

    @Test
    void preventsRemovingTheLastSuperAdmin() {
        RbacSnapshot snapshot = snapshot(
                List.of(role(1, "USER"), role(3, "SUPER_ADMIN")),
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
                new RbacPermission(10, "user.profile.read", "查看档案", "用户中心", ""),
                new RbacPermission(11, "social.checkin", "管理打卡", "观鸟记录", ""),
                new RbacPermission(12, RbacService.PERMISSION_RBAC_MANAGE,
                        "管理权限", "权限管理", ""));
        return new RbacSnapshot(roles, permissions, users, rolePermissions, userRoles);
    }

    private RbacRole role(Integer id, String code) {
        return new RbacRole(id, code, code, code, true);
    }

    private RbacUser user(Integer id, String username) {
        return new RbacUser(id, username, username);
    }
}
