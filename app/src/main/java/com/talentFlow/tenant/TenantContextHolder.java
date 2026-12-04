package com.talentFlow.tenant;

import java.util.UUID;

/**
 * Holds the current organization (tenant) for the executing thread.
 *
 * <p><strong>Threading rule:</strong> the context is a {@link ThreadLocal}, so it is only present on the
 * thread that set it. {@code JwtAuthenticationFilter} sets it for HTTP request threads.
 * <ul>
 *     <li>{@code @Async} work must run on an executor decorated with {@link TenantContextTaskDecorator},
 *     which copies the caller's tenant into the worker thread and clears it afterwards.</li>
 *     <li>{@code @Scheduled} jobs and other background code have no caller. They must establish the tenant
 *     explicitly for each unit of work with {@link #runAs(UUID, Runnable)}, using the organization stored
 *     on the job or entity, or run with no tenant when the work is genuinely tenant-agnostic.</li>
 * </ul>
 * Never rely on whatever happens to be left on a pooled thread.
 */
public final class TenantContextHolder {

    private static final ThreadLocal<UUID> CONTEXT = new ThreadLocal<>();

    private TenantContextHolder() {}

    public static void setTenantId(UUID tenantId) {
        if (tenantId == null) {
            throw new IllegalArgumentException("Tenant ID cannot be null");
        }
        CONTEXT.set(tenantId);
    }

    public static UUID getTenantId() {
        return CONTEXT.get();
    }

    public static void clear() {
        CONTEXT.remove();
    }

    /**
     * Runs {@code work} with {@code tenantId} as the current tenant, or with no tenant when it is
     * {@code null}, then restores whatever context the thread had before.
     */
    public static void runAs(UUID tenantId, Runnable work) {
        UUID previous = CONTEXT.get();
        try {
            if (tenantId == null) {
                CONTEXT.remove();
            } else {
                CONTEXT.set(tenantId);
            }
            work.run();
        } finally {
            if (previous == null) {
                CONTEXT.remove();
            } else {
                CONTEXT.set(previous);
            }
        }
    }
}
