package com.talentFlow.tenant;

import com.talentFlow.notification.domain.Notification;
import com.talentFlow.tenant.config.MongoTenantListener;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.mapping.event.BeforeConvertEvent;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MongoTenantListenerTest {

    private final MongoTenantListener listener = new MongoTenantListener();

    @Test
    void tenantAwareEntityPersistedInsideTenantContextGetsThatOrganization() {
        UUID orgId = UUID.randomUUID();
        Notification notification = new Notification();

        TenantContextHolder.runAs(orgId, () ->
                listener.onBeforeConvert(new BeforeConvertEvent<>(notification, "notifications")));

        assertThat(notification.getOrganization().getId()).isEqualTo(orgId);
    }

    @Test
    void tenantAwareEntityWithoutAnyTenantIsRejected() {
        Notification notification = new Notification();

        assertThatThrownBy(() -> listener.onBeforeConvert(new BeforeConvertEvent<>(notification, "notifications")))
                .isInstanceOf(IllegalStateException.class);
    }
}
