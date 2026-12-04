package com.talentFlow.integration;

import com.talentFlow.admin.domain.AdminAuditLog;
import com.talentFlow.admin.infrastructure.repository.AdminAuditLogRepository;
import com.talentFlow.auth.domain.User;
import com.talentFlow.auth.domain.enums.RoleName;
import com.talentFlow.auth.domain.enums.UserStatus;
import com.talentFlow.auth.infrastructure.repository.UserRepository;
import com.talentFlow.auth.infrastructure.security.JwtService;
import com.talentFlow.organization.domain.Organization;
import com.talentFlow.organization.infrastructure.repository.OrganizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Admin audit log API")
class AdminAuditLogControllerIntegrationTest extends BaseIntegrationTest {

    private static final String URL = "/api/v1/admin/audit-logs";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private AdminAuditLogRepository auditLogRepository;

    private Organization orgA;
    private User adminA;
    private User otherAdminA;
    private String adminAToken;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
        organizationRepository.deleteAll();

        orgA = organization("Audit Org A");
        Organization orgB = organization("Audit Org B");
        adminA = user("audit-admin-a@test.local", RoleName.ORG_ADMIN, orgA);
        otherAdminA = user("audit-admin-a2@test.local", RoleName.ORG_ADMIN, orgA);
        User adminB = user("audit-admin-b@test.local", RoleName.ORG_ADMIN, orgB);
        adminAToken = jwtService.generateToken(adminA.getEmail());

        LocalDateTime base = LocalDateTime.of(2026, 6, 1, 12, 0);
        audit(orgA, adminA, "USER_DEACTIVATED", "USER", base.minusDays(10));
        audit(orgA, adminA, "USER_STATUS_UPDATED", "USER", base.minusDays(5));
        audit(orgA, otherAdminA, "COURSE_PUBLISHED", "COURSE", base);
        audit(orgB, adminB, "USER_DEACTIVATED", "USER", base.minusDays(1));
    }

    private Organization organization(String name) {
        Organization organization = new Organization();
        organization.setName(name + " " + UUID.randomUUID());
        organization.setDescription("audit test");
        return organizationRepository.save(organization);
    }

    private User user(String email, RoleName role, Organization organization) {
        User user = new User();
        user.setOrganization(organization);
        user.setEmail(email);
        user.setPasswordHash("hash");
        user.setFirstName("Test");
        user.setLastName(role.name());
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setFailedLoginAttempts(0);
        return userRepository.save(user);
    }

    private void audit(Organization organization, User actor, String action, String resourceType, LocalDateTime createdAt) {
        AdminAuditLog log = new AdminAuditLog();
        log.setOrganization(organization);
        log.setActorUser(actor);
        log.setAction(action);
        log.setResourceType(resourceType);
        log.setResourceId(UUID.randomUUID());
        log.setDetails(action + " details");
        log.setCreatedAt(createdAt);
        auditLogRepository.save(log);
    }

    @Test
    void orgAdminSeesOnlyOwnOrganizationNewestFirst() throws Exception {
        mockMvc.perform(get(URL).header("Authorization", "Bearer " + adminAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(3)))
                .andExpect(jsonPath("$.content[*].organizationId", everyItem(is(orgA.getId().toString()))))
                .andExpect(jsonPath("$.content[*].action",
                        contains("COURSE_PUBLISHED", "USER_STATUS_UPDATED", "USER_DEACTIVATED")));
    }

    @Test
    void filtersByActorActionResourceTypeAndDateRange() throws Exception {
        mockMvc.perform(get(URL).header("Authorization", "Bearer " + adminAToken)
                        .param("actorId", otherAdminA.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].action", contains("COURSE_PUBLISHED")));

        mockMvc.perform(get(URL).header("Authorization", "Bearer " + adminAToken)
                        .param("action", "user_deactivated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].actorEmail", is(adminA.getEmail())));

        mockMvc.perform(get(URL).header("Authorization", "Bearer " + adminAToken)
                        .param("resourceType", "USER")
                        .param("from", "2026-05-25T00:00:00")
                        .param("to", "2026-06-01T00:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].action", contains("USER_STATUS_UPDATED")));
    }

    @Test
    void paginates() throws Exception {
        mockMvc.perform(get(URL).header("Authorization", "Bearer " + adminAToken)
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements", is(3)))
                .andExpect(jsonPath("$.totalPages", is(2)));
    }

    @Test
    void superAdminSeesAllOrganizations() throws Exception {
        User superAdmin = user("audit-super@test.local", RoleName.SUPER_ADMIN, null);

        mockMvc.perform(get(URL).header("Authorization", "Bearer " + jwtService.generateToken(superAdmin.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(4)));
    }

    @Test
    void invalidDateRangeIsBadRequest() throws Exception {
        mockMvc.perform(get(URL).header("Authorization", "Bearer " + adminAToken)
                        .param("from", "2026-06-02T00:00:00")
                        .param("to", "2026-06-01T00:00:00"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nonAdminsAreForbidden() throws Exception {
        for (RoleName role : new RoleName[]{RoleName.LEARNER, RoleName.INSTRUCTOR}) {
            User user = user("audit-" + role.name().toLowerCase() + "@test.local", role, orgA);
            mockMvc.perform(get(URL).header("Authorization", "Bearer " + jwtService.generateToken(user.getEmail())))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }
}
