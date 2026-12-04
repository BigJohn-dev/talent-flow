package com.talentFlow.tenant;

import com.talentFlow.progress.infrastructure.config.AsyncConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Pushes work through the real {@code progressTaskExecutor} bean definition. */
class TenantContextTaskDecoratorTest {

    private final TaskExecutor executor = new AsyncConfig().progressTaskExecutor();

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
        ((ThreadPoolTaskExecutor) executor).shutdown();
    }

    private UUID tenantSeenByAsyncTask() throws Exception {
        CompletableFuture<UUID> seen = new CompletableFuture<>();
        executor.execute(() -> seen.complete(TenantContextHolder.getTenantId()));
        return seen.get(5, TimeUnit.SECONDS);
    }

    @Test
    void asyncTaskRunsWithTheSubmittingThreadsTenant() throws Exception {
        UUID orgA = UUID.randomUUID();
        UUID orgB = UUID.randomUUID();

        TenantContextHolder.setTenantId(orgA);
        assertThat(tenantSeenByAsyncTask()).isEqualTo(orgA);

        TenantContextHolder.setTenantId(orgB);
        assertThat(tenantSeenByAsyncTask()).isEqualTo(orgB);
    }

    @Test
    void pooledThreadsDoNotLeakTenantToLaterTasks() throws Exception {
        TenantContextHolder.setTenantId(UUID.randomUUID());
        for (int i = 0; i < 10; i++) {
            tenantSeenByAsyncTask();
        }

        TenantContextHolder.clear();
        List<UUID> seen = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            seen.add(tenantSeenByAsyncTask());
        }

        assertThat(seen).containsOnlyNulls();
    }
}
