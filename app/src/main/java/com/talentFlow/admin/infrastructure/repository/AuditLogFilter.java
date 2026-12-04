package com.talentFlow.admin.infrastructure.repository;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Optional filters for searching admin audit logs. Every {@code null} field is ignored.
 *
 * @param actorUserId  id of the user who performed the action
 * @param action       action name, matched case-insensitively (e.g. {@code USER_STATUS_UPDATED})
 * @param resourceType resource type, matched case-insensitively (e.g. {@code USER})
 * @param resourceId   id of the affected resource
 * @param from         inclusive lower bound on {@code createdAt}
 * @param to           inclusive upper bound on {@code createdAt}
 */
public record AuditLogFilter(
        UUID actorUserId,
        String action,
        String resourceType,
        UUID resourceId,
        LocalDateTime from,
        LocalDateTime to
) {
}
