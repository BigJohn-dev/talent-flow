package com.talentFlow.admin.application;

import com.talentFlow.admin.domain.AdminAuditLog;
import com.talentFlow.admin.infrastructure.repository.AdminAuditLogRepository;
import com.talentFlow.admin.web.dto.AdminUserDetailResponse;
import com.talentFlow.admin.web.dto.AdminUserSummaryResponse;
import com.talentFlow.admin.web.dto.CreateInstructorRequest;
import com.talentFlow.admin.web.dto.CreateLearnerRequest;
import com.talentFlow.admin.web.dto.OnboardInstructorResponse;
import com.talentFlow.admin.web.dto.OnboardLearnerResponse;
import com.talentFlow.auth.application.AuthService;
import com.talentFlow.auth.domain.User;
import com.talentFlow.auth.domain.enums.RoleName;
import com.talentFlow.auth.domain.enums.UserStatus;
import com.talentFlow.auth.infrastructure.mail.AuthMailService;
import com.talentFlow.auth.infrastructure.repository.UserRepository;
import com.talentFlow.common.exception.ApiException;
import com.talentFlow.notification.application.NotificationService;
import com.talentFlow.tenant.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private final UserRepository userRepository;
    private final AdminAuditLogRepository adminAuditLogRepository;
    private final AuthMailService authMailService;
    private final AuthService authService;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;

    //TODO: Consider implementing cache warming strategy for frequently accessed user lists

    //PASSWORD_RESET_FRONTEND_URL
    @Value("${app.security.password-reset-frontend-url}")
    private String passwordResetFrontendUrl;


    //LOGIN_URL
    @Value("${app.security.login-url}")
    private String loginUrl;

    @Override
    public Page<AdminUserSummaryResponse> listUsers(String query, UserStatus status, Pageable pageable) {
        UUID orgId = TenantContextHolder.getTenantId();
        if (orgId == null) {
            // SUPER_ADMIN: can see all users across organizations
            return listUsersGlobally(query, status, pageable);
        }
        
        Page<User> users;
        if (query != null && !query.isBlank()) {
            users = userRepository.searchByOrganizationIdAndQuery(orgId, query.trim(), pageable);
        } else if (status != null) {
            users = userRepository.findByOrganizationIdAndStatus(orgId, status, pageable);
        } else {
            // Use the tenant-scoped method directly with pagination support
            users = userRepository.findAll(pageable);
        }
        return users.map(this::toSummaryResponse);
    }

    private Page<AdminUserSummaryResponse> listUsersGlobally(String query, UserStatus status, Pageable pageable) {
        Page<User> users;
        if (query != null && !query.isBlank()) {
            users = userRepository.searchByQuery(query.trim(), pageable);
        } else if (status != null) {
            users = userRepository.findByStatus(status, pageable);
        } else {
            users = userRepository.findAll(pageable);
        }
        return users.map(this::toSummaryResponse);
    }

    @Override
    public Page<AdminUserSummaryResponse> listInstructors(String query, UserStatus status, Pageable pageable) {
        UUID orgId = TenantContextHolder.getTenantId();
        if (orgId == null) {
            // SUPER_ADMIN: can see all instructors across organizations
            return listInstructorsGlobally(query, status, pageable);
        }
        
        Page<User> instructors;
        if (query != null && !query.isBlank()) {
            String trimmedQuery = query.trim();
            if (status != null) {
                instructors = userRepository.searchByOrganizationIdAndRoleAndStatusAndQuery(
                        orgId,
                        RoleName.INSTRUCTOR,
                        status,
                        trimmedQuery,
                        pageable
                );
            } else {
                instructors = userRepository.searchByOrganizationIdAndRoleAndQuery(orgId, RoleName.INSTRUCTOR, trimmedQuery, pageable);
            }
        } else if (status != null) {
            instructors = userRepository.findByOrganizationIdAndRoleAndStatus(orgId, RoleName.INSTRUCTOR, status, pageable);
        } else {
            instructors = userRepository.findByOrganizationIdAndRole(orgId, RoleName.INSTRUCTOR, pageable);
        }
        return instructors.map(this::toSummaryResponse);
    }

    private Page<AdminUserSummaryResponse> listInstructorsGlobally(String query, UserStatus status, Pageable pageable) {
        Page<User> instructors;
        if (query != null && !query.isBlank()) {
            String trimmedQuery = query.trim();
            if (status != null) {
                instructors = userRepository.searchByRoleAndStatusAndQuery(
                        RoleName.INSTRUCTOR,
                        status,
                        trimmedQuery,
                        pageable
                );
            } else {
                instructors = userRepository.searchByRoleAndQuery(RoleName.INSTRUCTOR, trimmedQuery, pageable);
            }
        } else if (status != null) {
            instructors = userRepository.findByRoleAndStatus(RoleName.INSTRUCTOR, status, pageable);
        } else {
            instructors = userRepository.findByRole(RoleName.INSTRUCTOR, pageable);
        }
        return instructors.map(this::toSummaryResponse);
    }

    @Override
    public Page<AdminUserSummaryResponse> listUnallocatedInterns(String query, UserStatus status, Pageable pageable) {
        Page<User> interns;
        if (query != null && !query.isBlank()) {
            String trimmedQuery = query.trim();
            if (status != null) {
                interns = userRepository.searchUnallocatedInternsByStatusAndQuery(
                        RoleName.LEARNER,
                        status,
                        trimmedQuery,
                        pageable
                );
            } else {
                interns = userRepository.searchUnallocatedInternsByQuery(RoleName.LEARNER, trimmedQuery, pageable);
            }
        } else if (status != null) {
            interns = userRepository.findUnallocatedInternsByStatus(RoleName.LEARNER, status, pageable);
        } else {
            interns = userRepository.findUnallocatedInterns(RoleName.LEARNER, pageable);
        }
        return interns.map(this::toSummaryResponse);
    }

    @Override
    public AdminUserDetailResponse getUser(UUID userId) {
        User user = getUserOrThrow(userId);
        return toDetailResponse(user);
    }

    @Override
    public AdminUserDetailResponse updateUserStatus(UUID userId, UserStatus newStatus, User actor) {
        User user = getUserOrThrow(userId);
        UserStatus previousStatus = user.getStatus();

        user.setStatus(newStatus);
        if (newStatus == UserStatus.ACTIVE) {
            user.setLockedUntil(null);
            user.setFailedLoginAttempts(0);
        } else if (newStatus != previousStatus) {
            user.revokeAllTokens();
        }

        User saved = userRepository.save(user);
        writeAudit(actor, "USER_STATUS_UPDATED", "USER", saved.getId(),
                "Changed status from " + previousStatus + " to " + newStatus);
        notifyUserStatusChanged(saved, previousStatus, newStatus);
        return toDetailResponse(saved);
    }

    @Override
    public OnboardInstructorResponse onboardInstructor(CreateInstructorRequest request, User actor) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }

        String temporaryPassword = generateTemporaryPassword();
        log.info(temporaryPassword);
        User instructor = new User();
        instructor.setEmail(email);
        instructor.setFirstName(request.firstName().trim());
        instructor.setLastName(request.lastName().trim());
        instructor.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        instructor.setRole(RoleName.INSTRUCTOR);
        instructor.setStatus(UserStatus.ACTIVE);
        instructor.setOrganization(actor.getOrganization());
        instructor.setFailedLoginAttempts(0);

        User saved;
        try {
            saved = userRepository.save(instructor);
        } catch (org.springframework.dao.DuplicateKeyException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }
        authMailService.sendInstructorWelcomeEmail(
                saved.getEmail(),
                saved.getFirstName(),
                temporaryPassword,
                loginUrl
        );
        writeAudit(actor, "INSTRUCTOR_ONBOARDED", "USER", saved.getId(),
                "Onboarded instructor " + saved.getEmail());

        return new OnboardInstructorResponse(
                saved.getId(),
                saved.getEmail(),
                "Instructor onboarded successfully. Welcome email sent."
        );
    }

    @Override
    public OnboardLearnerResponse onboardLearner(CreateLearnerRequest request, User actor) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }

        String temporaryPassword = generateTemporaryPassword();
        log.info(temporaryPassword);
        User learner = new User();
        learner.setEmail(email);
        learner.setFirstName(request.firstName().trim());
        learner.setLastName(request.lastName().trim());
        learner.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        learner.setRole(RoleName.LEARNER);
        learner.setStatus(UserStatus.ACTIVE);
        learner.setOrganization(actor.getOrganization());
        learner.setFailedLoginAttempts(0);

        User saved;
        try {
            saved = userRepository.save(learner);
        } catch (org.springframework.dao.DuplicateKeyException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered");
        }
        authMailService.sendLearnerWelcomeEmail(
                saved.getEmail(),
                saved.getFirstName(),
                temporaryPassword,
                loginUrl
        );
        writeAudit(actor, "LEARNER_ONBOARDED", "USER", saved.getId(),
                "Onboarded learner " + saved.getEmail());

        return new OnboardLearnerResponse(
                saved.getId(),
                saved.getEmail(),
                "Learner onboarded successfully. Welcome email sent."
        );
    }

    @Override
    public AdminUserDetailResponse deactivateUser(UUID userId, User actor) {
        User user = getUserOrThrow(userId);
        UserStatus previousStatus = user.getStatus();
        user.setStatus(UserStatus.DISABLED);
        user.setLockedUntil(null);
        user.setFailedLoginAttempts(0);
        user.revokeAllTokens();
        User saved = userRepository.save(user);
        writeAudit(actor, "USER_DEACTIVATED", "USER", saved.getId(),
                "Soft-offboarded user. Previous status was " + previousStatus);
        notifyUserDeactivated(saved, previousStatus);
        return toDetailResponse(saved);
    }

    @Override
    public void triggerPasswordReset(UUID userId, User actor) {
        User user = getUserOrThrow(userId);
        String resetToken = authService.generatePasswordResetToken(user);
        String resetLink = passwordResetFrontendUrl + "?token=" + resetToken;
        authMailService.sendPasswordResetEmail(user.getEmail(), user.getFirstName(), resetLink);
        writeAudit(actor, "PASSWORD_RESET_TRIGGERED", "USER", user.getId(),
                "Admin initiated password reset");
        notifyPasswordResetTriggered(user);
    }

    @Override
    public AdminUserDetailResponse updateUserRoles(UUID userId, RoleName role, User actor) {
        User user = getUserOrThrow(userId);
        RoleName previousRole = user.getRole();
        user.setRole(role);
        User saved = userRepository.save(user);

        writeAudit(actor, "USER_ROLES_UPDATED", "USER", saved.getId(),
                "Changed role from " + previousRole + " to " + saved.getRole());
        notifyRoleChanged(saved, previousRole, saved.getRole());
        return toDetailResponse(saved);
    }

    private User getUserOrThrow(UUID userId) {
        UUID orgId = TenantContextHolder.getTenantId();
        if (orgId == null) {
            // SUPER_ADMIN: can access any user
            return userRepository.findById(userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        }
        // ORG_ADMIN: can only access users within their organization
        return userRepository.findByIdInCurrentTenant(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found in your organization"));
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

    private AdminUserSummaryResponse toSummaryResponse(User user) {
        return new AdminUserSummaryResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getStatus().name(),
                user.getRole().name(),
                user.getLastLoginAt()
        );
    }

    private AdminUserDetailResponse toDetailResponse(User user) {
        return new AdminUserDetailResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getStatus().name(),
                user.getFailedLoginAttempts(),
                user.getLockedUntil(),
                user.getLastLoginAt(),
                user.getRole().name(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

    private String generateTemporaryPassword() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%";
        SecureRandom random = new SecureRandom();
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < 14; i++) {
            builder.append(chars.charAt(random.nextInt(chars.length())));
        }
        return builder.toString();
    }

    private void notifyUserStatusChanged(User user, UserStatus previousStatus, UserStatus newStatus) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", user.getId());
        payload.put("previousStatus", previousStatus.name());
        payload.put("newStatus", newStatus.name());

        notificationService.notifyUser(
                user.getId(),
                "ACCOUNT_STATUS_CHANGED",
                "Account status updated",
                "Your account status changed from " + previousStatus + " to " + newStatus + ".",
                payload
        );
    }

    private void notifyRoleChanged(User user, RoleName previousRole, RoleName newRole) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", user.getId());
        payload.put("previousRole", previousRole.name());
        payload.put("newRole", newRole.name());

        notificationService.notifyUser(
                user.getId(),
                "ROLE_CHANGED",
                "Account role updated",
                "Your account role changed from " + previousRole + " to " + newRole + ".",
                payload
        );
    }

    private void notifyUserDeactivated(User user, UserStatus previousStatus) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", user.getId());
        payload.put("previousStatus", previousStatus.name());
        payload.put("newStatus", UserStatus.DISABLED.name());

        notificationService.notifyUser(
                user.getId(),
                "ACCOUNT_DEACTIVATED",
                "Account deactivated",
                "Your account has been deactivated.",
                payload
        );
    }

    private void notifyPasswordResetTriggered(User user) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", user.getId());
        payload.put("email", user.getEmail());

        notificationService.notifyUser(
                user.getId(),
                "PASSWORD_RESET_TRIGGERED",
                "Password reset initiated",
                "A password reset was initiated for your account. Check your email.",
                payload
        );
    }
}
