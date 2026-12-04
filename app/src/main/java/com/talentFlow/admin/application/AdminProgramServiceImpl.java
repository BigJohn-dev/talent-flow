package com.talentFlow.admin.application;

import com.talentFlow.admin.domain.AdminAuditLog;
import com.talentFlow.admin.domain.Cohort;
import com.talentFlow.admin.domain.ProjectTeam;
import com.talentFlow.admin.domain.TeamMember;
import com.talentFlow.admin.infrastructure.repository.AdminAuditLogRepository;
import com.talentFlow.admin.infrastructure.repository.CohortRepository;
import com.talentFlow.admin.infrastructure.repository.ProjectTeamRepository;
import com.talentFlow.admin.infrastructure.repository.TeamMemberRepository;
import com.talentFlow.admin.web.dto.AllocateUserToTeamRequest;
import com.talentFlow.admin.web.dto.AutoAllocateTeamMembersResponse;
import com.talentFlow.admin.web.dto.CohortResponse;
import com.talentFlow.admin.web.dto.CreateCohortRequest;
import com.talentFlow.admin.web.dto.CreateProjectTeamRequest;
import com.talentFlow.admin.web.dto.ProjectTeamResponse;
import com.talentFlow.admin.web.dto.TeamMemberResponse;
import com.talentFlow.auth.domain.User;
import com.talentFlow.auth.domain.enums.RoleName;
import com.talentFlow.auth.infrastructure.repository.UserRepository;
import com.talentFlow.common.exception.ApiException;
import com.talentFlow.notification.application.NotificationService;
import com.talentFlow.tenant.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminProgramServiceImpl implements AdminProgramService {
    private static final int MAX_TEAM_SIZE = 10;

    private final CohortRepository cohortRepository;
    private final ProjectTeamRepository projectTeamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;
    private final AdminAuditLogRepository adminAuditLogRepository;
    private final NotificationService notificationService;



    @Override
    public CohortResponse createCohort(CreateCohortRequest request, User actor) {
        UUID orgId = actor.getOrganization().getId();
        if (cohortRepository.existsByOrganizationIdAndNameIgnoreCase(orgId, request.name().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "Cohort name already exists");
        }
        if (request.startDate().isBefore(java.time.LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cohort startDate cannot be in the past");
        }
        if (request.endDate().isBefore(java.time.LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cohort endDate cannot be in the past");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cohort endDate cannot be before startDate");
        }
        if (request.endDate().isEqual(request.startDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cohort endDate cannot be the same as startDate");
        }

        Cohort cohort = new Cohort();
        cohort.setName(request.name().trim());
        cohort.setDescription(request.description());
        cohort.setIntakeYear(request.intakeYear());
        cohort.setStartDate(request.startDate());
        cohort.setEndDate(request.endDate());
        cohort.setActive(true);
        cohort.setOrganization(actor.getOrganization());
        Cohort saved = cohortRepository.save(cohort);

        writeAudit(actor, "COHORT_CREATED", "COHORT", saved.getId(), "Created cohort " + saved.getName());
        return toCohortResponse(saved);
    }

    @Override
    public List<CohortResponse> listAllCohorts() {
        UUID orgId = TenantContextHolder.getTenantId();
        if (orgId == null) {
            // SUPER_ADMIN: can see all cohorts across organizations
            return cohortRepository.findAll().stream().map(this::toCohortResponse).toList();
        }
        return cohortRepository.findByOrganizationIdOrderByNameAsc(orgId).stream()
                .map(this::toCohortResponse).toList();
    }

    @Override
    public ProjectTeamResponse createProjectTeam(CreateProjectTeamRequest request, User actor) {
        UUID orgId = actor.getOrganization().getId();
        Cohort cohort = cohortRepository.findByIdInCurrentTenant(request.cohortId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Cohort not found in your organization"));
        projectTeamRepository.findByOrganizationIdAndCohortIdAndNameIgnoreCase(orgId, cohort.getId(), request.name().trim()).ifPresent(t -> {
            throw new ApiException(HttpStatus.CONFLICT, "Team name already exists in this cohort");
        });

        ProjectTeam team = new ProjectTeam();
        team.setCohort(cohort);
        team.setName(request.name().trim());
        team.setDescription(request.description());
        team.setOrganization(actor.getOrganization());
        ProjectTeam saved = projectTeamRepository.save(team);

        writeAudit(actor, "TEAM_CREATED", "TEAM", saved.getId(), "Created team " + saved.getName());
        return toTeamResponse(saved);
    }

    @Override
    public List<ProjectTeamResponse> listAllProjectTeams() {
        UUID orgId = TenantContextHolder.getTenantId();
        if (orgId == null) {
            // SUPER_ADMIN: can see all teams across organizations
            return projectTeamRepository.findAll().stream().map(this::toTeamResponse).toList();
        }
        return projectTeamRepository.findAllInCurrentTenant().stream()
                .map(this::toTeamResponse).toList();
    }

    @Override
    public TeamMemberResponse allocateUserToTeam(UUID teamId, AllocateUserToTeamRequest request, User actor) {
        UUID orgId = actor.getOrganization().getId();
        ProjectTeam team = projectTeamRepository.findByIdInCurrentTenant(teamId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Team not found in your organization"));
        User user = userRepository.findByIdInCurrentTenant(request.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found in your organization"));

        String id = TeamMember.buildId(team.getId(), user.getId());
        boolean alreadyMember = teamMemberRepository.existsById(id);
        long currentTeamSize = teamMemberRepository.countByTeamId(teamId);
        if (!alreadyMember && currentTeamSize >= MAX_TEAM_SIZE) {
            throw new ApiException(HttpStatus.CONFLICT, "Team has reached max capacity of " + MAX_TEAM_SIZE);
        }

        TeamMember member = teamMemberRepository.findById(id).orElseGet(TeamMember::new);
        member.setId(id);
        member.setTeam(team);
        member.setUser(user);
        member.setTeamRole(request.teamRole().trim());
        member.setOrganization(actor.getOrganization());

        TeamMember saved = teamMemberRepository.save(member);
        writeAudit(actor, "TEAM_MEMBER_ALLOCATED", "TEAM", team.getId(),
                "Allocated user " + user.getEmail() + " as " + saved.getTeamRole());
        notifyTeamAllocated(team, user, saved.getTeamRole(), false);

        return new TeamMemberResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName() + " " + user.getLastName(),
                saved.getTeamRole()
        );
    }

    @Override
    public AutoAllocateTeamMembersResponse autoAllocateUnallocatedInterns(UUID teamId, User actor) {
        ProjectTeam team = projectTeamRepository.findByIdInCurrentTenant(teamId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Team not found in your organization"));

        long currentTeamSize = teamMemberRepository.countByTeamId(teamId);
        if (currentTeamSize > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Team already has members; auto-allocation only supports empty teams");
        }
        if (currentTeamSize >= MAX_TEAM_SIZE) {
            throw new ApiException(HttpStatus.CONFLICT, "Team has reached max capacity of " + MAX_TEAM_SIZE);
        }

        int slotsToFill = (int) (MAX_TEAM_SIZE - currentTeamSize);
        // findUnallocatedInterns already tenant-scoped via UserRepositoryImpl
        List<User> unallocatedInterns = userRepository.findUnallocatedInterns(
                RoleName.LEARNER,
                PageRequest.of(0, slotsToFill)
        ).getContent();

        if (unallocatedInterns.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "No unallocated interns available");
        }

        List<TeamMemberResponse> allocatedMembers = new ArrayList<>();
        for (User intern : unallocatedInterns) {
            TeamMember member = new TeamMember();
            member.setId(TeamMember.buildId(team.getId(), intern.getId()));
            member.setTeam(team);
            member.setUser(intern);
            member.setTeamRole("INTERN");
            member.setOrganization(actor.getOrganization());
            teamMemberRepository.save(member);
            notifyTeamAllocated(team, intern, "INTERN", true);

            allocatedMembers.add(new TeamMemberResponse(
                    intern.getId(),
                    intern.getEmail(),
                    intern.getFirstName() + " " + intern.getLastName(),
                    "INTERN"
            ));
        }

        writeAudit(actor, "TEAM_AUTO_ALLOCATED", "TEAM", team.getId(),
                "Auto-allocated " + allocatedMembers.size() + " unallocated interns");

        return new AutoAllocateTeamMembersResponse(
                team.getId(),
                allocatedMembers.size(),
                MAX_TEAM_SIZE,
                allocatedMembers
        );
    }

    @Override
    public List<TeamMemberResponse> listTeamMembers(UUID teamId) {
        projectTeamRepository.findById(teamId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Team not found"));

        return teamMemberRepository.findByTeamIdOrderByCreatedAtAsc(teamId).stream()
                .map(this::toTeamMemberResponse)
                .toList();
    }

    @Override
    public List<ProjectTeamResponse> listCohortTeams(UUID cohortId) {
        UUID orgId = TenantContextHolder.getTenantId();
        if (orgId == null) {
            // SUPER_ADMIN: Legacy behavior - no tenant check
            return projectTeamRepository.findByCohortId(cohortId).stream().map(this::toTeamResponse).toList();
        }
        return projectTeamRepository.findByOrganizationIdAndCohortId(orgId, cohortId).stream()
                .map(this::toTeamResponse).toList();
    }

    @Override
    public List<TeamMemberResponse> listAllAllocatedInterns() {
        return teamMemberRepository.findByOrderByCreatedAtAsc().stream()
                .map(this::toTeamMemberResponse)
                .toList();
    }

    private CohortResponse toCohortResponse(Cohort cohort) {
        return new CohortResponse(
                cohort.getId(),
                cohort.getName(),
                cohort.getDescription(),
                cohort.getIntakeYear(),
                cohort.getStartDate(),
                cohort.getEndDate(),
                cohort.isActive()
        );
    }

    private ProjectTeamResponse toTeamResponse(ProjectTeam team) {
        return new ProjectTeamResponse(
                team.getId(),
                team.getCohort().getId(),
                team.getName(),
                team.getDescription()
        );
    }

    private TeamMemberResponse toTeamMemberResponse(TeamMember member) {
        return new TeamMemberResponse(
                member.getUser().getId(),
                member.getUser().getEmail(),
                member.getUser().getFirstName() + " " + member.getUser().getLastName(),
                member.getTeamRole()
        );
    }

    private void writeAudit(User actor, String action, String resourceType, UUID resourceId, String details) {
        AdminAuditLog auditLog = new AdminAuditLog();
        auditLog.setActorUser(actor);
        auditLog.setAction(action);
        auditLog.setResourceType(resourceType);
        auditLog.setResourceId(resourceId);
        auditLog.setDetails(details);
        adminAuditLogRepository.save(auditLog);
    }

    private void notifyTeamAllocated(ProjectTeam team, User user, String teamRole, boolean autoAllocated) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("teamId", team.getId());
        payload.put("teamName", team.getName());
        payload.put("cohortId", team.getCohort().getId());
        payload.put("teamRole", teamRole);
        payload.put("autoAllocated", autoAllocated);

        notificationService.notifyUser(
                user.getId(),
                "TEAM_ALLOCATED",
                "Team allocation update",
                "You have been allocated to team " + team.getName() + ".",
                payload
        );
    }
}
