package com.eco.bird.rbac.api;

import java.util.List;

public record UserDepartmentsRequest(List<Integer> departmentIds) {
}
