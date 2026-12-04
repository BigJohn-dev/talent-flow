package com.talentFlow.admin.infrastructure.repository;

import com.talentFlow.admin.domain.AdminAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AdminAuditLogRepositoryCustom {

    /**
     * Searches audit logs matching {@code filter}. Results are scoped to the current tenant by
     * {@code TenantScopedQueryAspect}; without a tenant (super admin) all organizations are searched.
     */
    Page<AdminAuditLog> search(AuditLogFilter filter, Pageable pageable);
}
