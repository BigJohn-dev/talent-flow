package com.talentFlow.course.infrastructure.repository;

import com.talentFlow.auth.domain.User;
import com.talentFlow.course.domain.Course;
import com.talentFlow.course.domain.enums.CourseStatus;
import com.talentFlow.tenant.repository.TenantScopedRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseRepository extends TenantScopedRepository<Course, UUID> {
    
    // Legacy methods for SUPER_ADMIN (no tenant filter)
    List<Course> findByStatus(CourseStatus status);
    List<Course> findByCreatedByUser(User user);
    Optional<Course> findByTitleIgnoreCase(String title);
    
    // Tenant-scoped methods
    @Query("{ 'organization.$id': ?0, 'status': ?1 }")
    List<Course> findByOrganizationIdAndStatus(UUID organizationId, CourseStatus status);

    @Query("{ 'organization.$id': ?0, 'createdByUser.$id': ?1 }")
    List<Course> findByOrganizationIdAndCreatedByUser(UUID organizationId, UUID userId);

    @Query("{ 'organization.$id': ?0, 'title': { $regex: ?1, $options: 'i' } }")
    Optional<Course> findByOrganizationIdAndTitleIgnoreCase(UUID organizationId, String title);
}