package com.talentFlow.admin.application;

import com.talentFlow.admin.domain.AdminAuditLog;
import com.talentFlow.admin.infrastructure.repository.AdminAuditLogRepository;
import com.talentFlow.admin.infrastructure.repository.AuditLogFilter;
import com.talentFlow.admin.web.dto.AdminAuditLogResponse;
import com.talentFlow.auth.domain.User;
import com.talentFlow.common.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdminAuditLogServiceImpl implements AdminAuditLogService {

    private final AdminAuditLogRepository adminAuditLogRepository;

    @Override
    public Page<AdminAuditLogResponse> searchAuditLogs(AuditLogFilter filter, Pageable pageable) {
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "'from' must not be after 'to'");
        }
        return adminAuditLogRepository.search(filter, pageable).map(AdminAuditLogServiceImpl::toResponse);
    }

    static AdminAuditLogResponse toResponse(AdminAuditLog log) {
        User actor = log.getActorUser();
        return new AdminAuditLogResponse(
                log.getId(),
                log.getOrganization() == null ? null : log.getOrganization().getId(),
                actor == null ? null : actor.getId(),
                actor == null ? null : actor.getEmail(),
                actor == null ? null : fullName(actor),
                log.getAction(),
                log.getResourceType(),
                log.getResourceId(),
                log.getDetails(),
                log.getCreatedAt()
        );
    }

    private static String fullName(User user) {
        String first = user.getFirstName() == null ? "" : user.getFirstName().trim();
        String last = user.getLastName() == null ? "" : user.getLastName().trim();
        String name = (first + " " + last).trim();
        return name.isEmpty() ? null : name;
    }
}
