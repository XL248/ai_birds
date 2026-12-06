package com.eco.bird.rbac.domain;

import java.util.List;

public record EffectiveAuthorization(List<String> roles, List<String> permissions) {
    public static EffectiveAuthorization empty() {
        return new EffectiveAuthorization(List.of(), List.of());
    }

    public boolean hasRole(String roleCode) {
        return roles.contains(roleCode);
    }
}
