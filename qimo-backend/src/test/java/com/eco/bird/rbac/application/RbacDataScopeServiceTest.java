package com.eco.bird.rbac.application;

import com.eco.bird.rbac.domain.RbacDataScope;
import com.eco.bird.rbac.domain.RbacDepartment;
import com.eco.bird.rbac.domain.RbacRepository;
import com.eco.bird.rbac.domain.RbacRole;
import com.eco.bird.rbac.domain.RbacSnapshot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RbacDataScopeServiceTest {
    @Test
    void includesOwnDepartmentAndDescendants() {
        RbacRepository repository = mock(RbacRepository.class);
        RbacRole role = new RbacRole(
                1, "MANAGER", "管理者", "", false, false, false,
                "ACTIVE", "DEPT_AND_CHILD");
        RbacSnapshot snapshot = new RbacSnapshot(
                List.of(role),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new RbacDepartment(1, null, "ROOT", "总部", null, "ACTIVE", false, 10),
                        new RbacDepartment(2, 1, "TECH", "技术组", null, "ACTIVE", false, 20),
                        new RbacDepartment(3, 2, "FIELD", "观察组", null, "ACTIVE", false, 30)),
                List.of(),
                Map.of(),
                Map.of(),
                Map.of(10, List.of(1)),
                Map.of(10, List.of(2)),
                Map.of());
        when(repository.loadSnapshot()).thenReturn(snapshot);

        RbacDataScope scope = new RbacDataScopeService(repository).resolve(10);

        assertEquals(Set.of(2, 3), scope.departmentIds());
        assertFalse(scope.selfAllowed());
    }
}
