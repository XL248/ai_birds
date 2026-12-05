package com.eco.bird.rbac.api;

import java.util.List;

public record UserRolesRequest(List<Integer> roleIds) {
}
