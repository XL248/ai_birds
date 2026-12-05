package com.eco.bird.rbac.infrastructure;

import lombok.Data;

import java.time.LocalDateTime;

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
        private String status;
        private String dataScope;
    }

    @Data
    public static class PermissionRow {
        private Integer id;
        private String code;
        private String name;
        private String module;
        private String description;
        private Boolean builtIn;
        private String status;
        private String riskLevel;
    }

    @Data
    public static class UserRow {
        private Integer id;
        private String username;
        private String nickname;
        private String email;
        private String status;
    }

    @Data
    public static class DepartmentRow {
        private Integer id;
        private Integer parentId;
        private String code;
        private String name;
        private Integer leaderUserId;
        private String status;
        private Boolean defaultDepartment;
        private Integer sortOrder;
    }

    @Data
    public static class PermissionPackageRow {
        private Integer id;
        private String code;
        private String name;
        private String description;
        private String status;
    }

    @Data
    public static class PermissionDependencyRow {
        private Integer permissionId;
        private Integer requiredPermissionId;
    }

    @Data
    public static class AuditLogRow {
        private Long id;
        private Integer operatorId;
        private String operatorName;
        private String targetType;
        private Integer targetId;
        private String action;
        private String beforeValue;
        private String afterValue;
        private String clientIp;
        private LocalDateTime createdAt;
    }

    @Data
    public static class AssignmentRow {
        private Integer ownerId;
        private Integer targetId;
    }
}
