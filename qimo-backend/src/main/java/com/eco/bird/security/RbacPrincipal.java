package com.eco.bird.security;

import java.util.List;

public record RbacPrincipal(
        Integer userId,
        String username,
        String sessionId,
        List<String> roles,
        List<String> permissions) {
}
