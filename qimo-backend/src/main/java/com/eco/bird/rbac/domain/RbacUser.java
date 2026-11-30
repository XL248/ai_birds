package com.eco.bird.rbac.domain;

public record RbacUser(
        Integer id,
        String username,
        String nickname,
        String email,
        String status) {
}
