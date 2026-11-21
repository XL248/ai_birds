package com.eco.bird.rbac.infrastructure;

import lombok.Data;

public final class RbacRows {
    private RbacRows() {
    }

    @Data
    public static class RoleRow {
        private Integer id;
        private String code;
        private String name;
        private String description;
        private Boolean builtIn;
        private Boolean rootRole;
        private Boolean defaultRole;
    }

    @Data
    public static class PermissionRow {
        private Integer id;
        private String code;
        private String name;
        private String module;
        private String description;
        private Boolean builtIn;
    }

    @Data
    public static class UserRow {
        private Integer id;
        private String username;
        private String nickname;
    }

    @Data
    public static class AssignmentRow {
        private Integer ownerId;
        private Integer targetId;
    }
}
