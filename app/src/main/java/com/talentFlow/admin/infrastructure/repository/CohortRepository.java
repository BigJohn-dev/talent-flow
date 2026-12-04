package com.talentFlow.admin.infrastructure.repository;

import com.talentFlow.admin.domain.Cohort;
import com.talentFlow.tenant.repository.TenantScopedRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.UUID;

public interface CohortRepository extends TenantScopedRepository<Cohort, UUID> {
    
    @Query(value = "{ 'organization.$id': ?0 }", sort = "{ 'name': 1 }")
    List<Cohort> findByOrganizationIdOrderByNameAsc(UUID organizationId);

    @Query("{ 'organization.$id': ?0, 'name': { $regex: ?1, $options: 'i' } }")
    boolean existsByOrganizationIdAndNameIgnoreCase(UUID organizationId, String name);
}