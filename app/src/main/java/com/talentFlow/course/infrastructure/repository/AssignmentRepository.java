package com.talentFlow.course.infrastructure.repository;

import com.talentFlow.course.domain.Assignment;
import com.talentFlow.course.domain.Course;
import com.talentFlow.tenant.repository.TenantScopedRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentRepository extends TenantScopedRepository<Assignment, UUID> {
    
    // Legacy methods for backward compatibility
    List<Assignment> findByCourse(Course course);
    Page<Assignment> findByCourseIn(List<Course> courses, Pageable pageable);
    Optional<Assignment> findByCourseAndTitleIgnoreCase(Course course, String title);
    
    // Tenant-scoped methods
    @Query("{ 'organization.$id': ?0, 'course.$id': ?1 }")
    List<Assignment> findByOrganizationIdAndCourse(UUID organizationId, UUID courseId);

    @Query("{ 'organization.$id': ?0, 'course.$id': { $in: ?1 } }")
    Page<Assignment> findByOrganizationIdAndCourseIdIn(UUID organizationId, List<UUID> courseIds, Pageable pageable);

    @Query("{ 'organization.$id': ?0, 'course.$id': ?1, 'title': { $regex: ?2, $options: 'i' } }")
    Optional<Assignment> findByOrganizationIdAndCourseAndTitleIgnoreCase(UUID organizationId, UUID courseId, String title);
}