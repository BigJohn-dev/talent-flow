package com.talentFlow.admin.web.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminAuditLogResponse(
        UUID id,
        UUID organizationId,
        UUID actorUserId,
        String actorEmail,
        String actorName,
        String action,
        String resourceType,
        UUID resourceId,
        String details,
        LocalDateTime createdAt
) {
}
