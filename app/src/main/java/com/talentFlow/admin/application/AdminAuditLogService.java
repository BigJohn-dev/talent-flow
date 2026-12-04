package com.talentFlow.admin.application;

import com.talentFlow.admin.infrastructure.repository.AuditLogFilter;
import com.talentFlow.admin.web.dto.AdminAuditLogResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AdminAuditLogService {

    Page<AdminAuditLogResponse> searchAuditLogs(AuditLogFilter filter, Pageable pageable);
}
