package com.talentFlow.admin.infrastructure.repository;

import com.talentFlow.admin.domain.ProjectTeam;
import com.talentFlow.tenant.repository.TenantScopedRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectTeamRepository extends TenantScopedRepository<ProjectTeam, UUID> {
    
    // Legacy method for SUPER_ADMIN (no tenant filter)
    List<ProjectTeam> findByCohortId(UUID cohortId);
    Optional<ProjectTeam> findByCohortIdAndNameIgnoreCase(UUID cohortId, String name);
    
    // Tenant-scoped methods
    @Query("{ 'organization.$id': ?0, 'cohort.$id': ?1 }")
    List<ProjectTeam> findByOrganizationIdAndCohortId(UUID organizationId, UUID cohortId);

    @Query("{ 'organization.$id': ?0, 'cohort.$id': ?1, 'name': { $regex: ?2, $options: 'i' } }")
    Optional<ProjectTeam> findByOrganizationIdAndCohortIdAndNameIgnoreCase(UUID organizationId, UUID cohortId, String name);
}