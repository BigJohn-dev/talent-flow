package com.talentFlow.tenant;

import org.springframework.core.task.TaskDecorator;

import java.util.UUID;

/**
 * Propagates the submitting thread's tenant to {@code @Async} / executor tasks. The tenant is captured
 * when the task is submitted, set on the worker thread while the task runs, and cleared afterwards,
 * so pooled threads never leak a tenant from one task to the next.
 */
public class TenantContextTaskDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable runnable) {
        UUID tenantId = TenantContextHolder.getTenantId();
        return () -> TenantContextHolder.runAs(tenantId, runnable);
    }
}
