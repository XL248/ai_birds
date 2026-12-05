package com.eco.bird.rbac.api;

import java.util.List;

public record RoleDataScopeRequest(String dataScope, List<Integer> departmentIds) {
}
