package com.talentFlow.tenant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantContextHolderTest {

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
    }

    @Test
    void runAsSetsTenantAndRestoresPreviousContext() {
        UUID outer = UUID.randomUUID();
        UUID inner = UUID.randomUUID();
        AtomicReference<UUID> seen = new AtomicReference<>();
        TenantContextHolder.setTenantId(outer);

        TenantContextHolder.runAs(inner, () -> seen.set(TenantContextHolder.getTenantId()));

        assertThat(seen.get()).isEqualTo(inner);
        assertThat(TenantContextHolder.getTenantId()).isEqualTo(outer);
    }

    @Test
    void runAsNullRunsWithoutTenant() {
        TenantContextHolder.setTenantId(UUID.randomUUID());
        AtomicReference<UUID> seen = new AtomicReference<>(UUID.randomUUID());

        TenantContextHolder.runAs(null, () -> seen.set(TenantContextHolder.getTenantId()));

        assertThat(seen.get()).isNull();
    }

    @Test
    void runAsClearsContextEvenWhenWorkThrows() {
        assertThatThrownBy(() -> TenantContextHolder.runAs(UUID.randomUUID(), () -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(TenantContextHolder.getTenantId()).isNull();
    }
}
