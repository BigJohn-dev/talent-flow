package com.talentFlow.common.storage.worker;

import com.talentFlow.auth.domain.User;
import com.talentFlow.auth.domain.enums.RoleName;
import com.talentFlow.auth.infrastructure.repository.UserRepository;
import com.talentFlow.common.storage.data.MediaUploadJob;
import com.talentFlow.common.storage.data.repository.MediaUploadJobRepository;
import com.talentFlow.common.storage.enums.MediaUploadTargetType;
import com.talentFlow.common.storage.enums.UploadStatus;
import com.talentFlow.common.storage.service.FileStorageService;
import com.talentFlow.course.domain.Course;
import com.talentFlow.course.infrastructure.repository.CourseMaterialRepository;
import com.talentFlow.course.infrastructure.repository.CourseRepository;
import com.talentFlow.course.infrastructure.repository.LessonRepository;
import com.talentFlow.notification.application.NotificationService;
import com.talentFlow.organization.domain.Organization;
import com.talentFlow.tenant.TenantContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MediaUploadWorkerTest {

    private final MediaUploadJobRepository jobRepository = mock(MediaUploadJobRepository.class);
    private final FileStorageService fileStorageService = mock(FileStorageService.class);
    private final NotificationService notificationService = mock(NotificationService.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final CourseRepository courseRepository = mock(CourseRepository.class);

    private final MediaUploadWorker worker = new MediaUploadWorker(
            jobRepository, fileStorageService, notificationService, userRepository, courseRepository,
            mock(CourseMaterialRepository.class), mock(LessonRepository.class));

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
    }

    private MediaUploadJob pendingJob(UUID orgId, int attempts, int maxAttempts) {
        Organization organization = new Organization();
        organization.setId(orgId);
        MediaUploadJob job = new MediaUploadJob();
        job.setId(UUID.randomUUID());
        job.setOrganization(organization);
        job.setTargetType(MediaUploadTargetType.COURSE_COVER);
        job.setTargetId(UUID.randomUUID());
        job.setInitiatedByUserId(UUID.randomUUID());
        job.setStatus(UploadStatus.PENDING);
        job.setAttempts(attempts);
        job.setMaxAttempts(maxAttempts);
        job.setNextAttemptAt(LocalDateTime.now());
        when(jobRepository.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(eq(UploadStatus.PENDING), any()))
                .thenReturn(List.of(job));
        when(jobRepository.findById(job.getId())).thenReturn(Optional.of(job));
        when(courseRepository.findById(job.getTargetId())).thenReturn(Optional.of(new Course()));
        return job;
    }

    /** Records the tenant that is active whenever a notification is sent. */
    private List<UUID> recordNotificationTenants() {
        List<UUID> tenants = new ArrayList<>();
        doAnswer(invocation -> tenants.add(TenantContextHolder.getTenantId()))
                .when(notificationService).notifyUser(any(), anyString(), anyString(), anyString(), any());
        return tenants;
    }

    @Test
    void completedJobIsProcessedAndNotifiedUnderItsOwnOrganization() {
        UUID orgId = UUID.randomUUID();
        MediaUploadJob job = pendingJob(orgId, 0, 3);
        when(fileStorageService.uploadBytes(any(), any(), any(), any())).thenReturn("https://cdn/cover.png");
        List<UUID> notificationTenants = recordNotificationTenants();

        worker.processPendingUploads();

        assertThat(job.getStatus()).isEqualTo(UploadStatus.COMPLETED);
        assertThat(notificationTenants).containsExactly(orgId);
        assertThat(TenantContextHolder.getTenantId()).isNull();
    }

    @Test
    void jobDoesNotInheritATenantLeftOnTheSchedulerThread() {
        UUID jobOrg = UUID.randomUUID();
        MediaUploadJob job = pendingJob(jobOrg, 0, 3);
        when(fileStorageService.uploadBytes(any(), any(), any(), any())).thenReturn("https://cdn/cover.png");
        List<UUID> notificationTenants = recordNotificationTenants();
        UUID strayTenant = UUID.randomUUID();
        TenantContextHolder.setTenantId(strayTenant);

        worker.processPendingUploads();

        assertThat(job.getStatus()).isEqualTo(UploadStatus.COMPLETED);
        assertThat(notificationTenants).containsExactly(jobOrg);
        assertThat(TenantContextHolder.getTenantId()).isEqualTo(strayTenant);
    }

    @Test
    void superAdminsAreLookedUpWithoutTenantScopeOnFinalFailure() {
        UUID orgId = UUID.randomUUID();
        pendingJob(orgId, 2, 3);
        when(fileStorageService.uploadBytes(any(), any(), any(), any())).thenThrow(new RuntimeException("s3 down"));
        AtomicReference<UUID> tenantDuringAdminLookup = new AtomicReference<>(UUID.randomUUID());
        User admin = new User();
        admin.setId(UUID.randomUUID());
        admin.setRole(RoleName.SUPER_ADMIN);
        when(userRepository.findByRole(eq(RoleName.SUPER_ADMIN), any(Pageable.class))).thenAnswer(invocation -> {
            tenantDuringAdminLookup.set(TenantContextHolder.getTenantId());
            Page<User> page = new PageImpl<>(List.of(admin));
            return page;
        });
        List<UUID> notificationTenants = recordNotificationTenants();

        worker.processPendingUploads();

        assertThat(tenantDuringAdminLookup.get()).isNull();
        // uploader notification + admin escalation, both attributed to the job's organization
        assertThat(notificationTenants).containsExactly(orgId, orgId);
    }
}
