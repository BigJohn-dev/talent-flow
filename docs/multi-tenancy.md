# Multi-tenancy and background work

The current organization (tenant) lives in `TenantContextHolder`, which is a `ThreadLocal`. It is used to:

- stamp `organization` onto new `TenantAware` documents (`MongoTenantListener`); without a tenant this throws `IllegalStateException`;
- scope `MongoTemplate` queries on `TenantAware` types to that organization (`TenantScopedQueryAspect`).

`JwtAuthenticationFilter` sets the tenant on HTTP request threads and clears it afterwards. Any other thread starts with **no tenant**, so background code has to follow these rules.

## Threading rules

1. **`@Async` / executor tasks:** run them on an executor that uses `TenantContextTaskDecorator`. It captures the caller's tenant when the task is submitted, sets it on the worker thread, and clears it when the task finishes. `progressTaskExecutor` (in `AsyncConfig`) is already configured this way, and any new executor must be too.
2. **`@Scheduled` jobs and other background work:** there is no caller to copy a tenant from. Wrap each unit of work in `TenantContextHolder.runAs(tenantId, ...)`, using the organization stored on the job or entity being processed. `MediaUploadWorker` does this per job.
3. **Tenant-agnostic work** (e.g. polling jobs across all organizations, or looking up super admins, who belong to no organization): run inside `TenantContextHolder.runAs(null, ...)`, so it never inherits a stray tenant from a pooled thread. `OutboundEmailWorker` runs this way.
4. **Set `organization` explicitly when you know it.** For example, `WebSocketNotificationService` attributes each notification to the recipient's organization instead of relying on the thread's context.

`runAs` always restores the thread's previous context, even when the work throws.
