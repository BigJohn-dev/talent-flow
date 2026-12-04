package com.talentFlow.admin.application;

import com.talentFlow.admin.domain.AdminAuditLog;
import com.talentFlow.admin.infrastructure.repository.AdminAuditLogRepository;
import com.talentFlow.admin.infrastructure.repository.AuditLogFilter;
import com.talentFlow.admin.web.dto.AdminAuditLogResponse;
import com.talentFlow.auth.domain.User;
import com.talentFlow.common.exception.ApiException;
import com.talentFlow.organization.domain.Organization;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminAuditLogServiceImplTest {

    private final AdminAuditLogRepository repository = mock(AdminAuditLogRepository.class);
    private final AdminAuditLogServiceImpl service = new AdminAuditLogServiceImpl(repository);

    @Test
    void rejectsFromAfterTo() {
        LocalDateTime now = LocalDateTime.now();
        AuditLogFilter filter = new AuditLogFilter(null, null, null, null, now, now.minusDays(1));

        assertThatThrownBy(() -> service.searchAuditLogs(filter, PageRequest.of(0, 10)))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(repository);
    }

    @Test
    void mapsAuditLogsToResponses() {
        Organization org = new Organization();
        org.setId(UUID.randomUUID());
        User actor = new User();
        actor.setId(UUID.randomUUID());
        actor.setEmail("admin@test.local");
        actor.setFirstName("Ada");
        actor.setLastName("Admin");
        AdminAuditLog log = new AdminAuditLog();
        log.setId(UUID.randomUUID());
        log.setOrganization(org);
        log.setActorUser(actor);
        log.setAction("USER_DEACTIVATED");
        log.setResourceType("USER");
        log.setResourceId(UUID.randomUUID());
        log.setDetails("details");
        log.setCreatedAt(LocalDateTime.of(2026, 3, 1, 12, 0));
        when(repository.search(any(), any())).thenReturn(new PageImpl<>(List.of(log)));

        AdminAuditLogResponse response = service
                .searchAuditLogs(new AuditLogFilter(null, null, null, null, null, null), PageRequest.of(0, 10))
                .getContent().get(0);

        assertThat(response.id()).isEqualTo(log.getId());
        assertThat(response.organizationId()).isEqualTo(org.getId());
        assertThat(response.actorUserId()).isEqualTo(actor.getId());
        assertThat(response.actorEmail()).isEqualTo("admin@test.local");
        assertThat(response.actorName()).isEqualTo("Ada Admin");
        assertThat(response.action()).isEqualTo("USER_DEACTIVATED");
        assertThat(response.resourceType()).isEqualTo("USER");
        assertThat(response.resourceId()).isEqualTo(log.getResourceId());
        assertThat(response.createdAt()).isEqualTo(log.getCreatedAt());
    }

    @Test
    void toleratesMissingActor() {
        AdminAuditLog log = new AdminAuditLog();
        log.setAction("SYSTEM");

        AdminAuditLogResponse response = AdminAuditLogServiceImpl.toResponse(log);

        assertThat(response.actorUserId()).isNull();
        assertThat(response.actorEmail()).isNull();
        assertThat(response.organizationId()).isNull();
    }
}
