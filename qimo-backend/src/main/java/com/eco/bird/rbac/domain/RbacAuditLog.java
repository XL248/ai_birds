package com.eco.bird.rbac.domain;

import java.time.LocalDateTime;

public record RbacAuditLog(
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
