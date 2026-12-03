package com.eco.bird.rbac.api;

import java.time.LocalDateTime;

public record RbacAuditLogResponse(
        Long id,
        Integer operatorId,
        String operatorName,
        String targetType,
        Integer targetId,
        String action,
        String beforeValue,
        String afterValue,
        String clientIp,
        LocalDateTime createdAt) {
}
