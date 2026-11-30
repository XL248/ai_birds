package com.eco.bird.rbac.api;

import java.util.List;

public record RbacUserResponse(
        Integer id,
        String username,
        String nickname,
        String email,
        String status,
        List<Integer> roleIds,
        List<String> roleCodes,
        List<Integer> departmentIds) {
}
