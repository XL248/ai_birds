package com.eco.bird.rbac.domain;

import java.util.Set;

public record RbacDataScope(
        boolean allData,
        boolean selfAllowed,
        Set<Integer> departmentIds) {
}
