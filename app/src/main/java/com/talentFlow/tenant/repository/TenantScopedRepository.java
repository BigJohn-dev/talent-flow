package com.talentFlow.tenant.repository;

import com.talentFlow.tenant.TenantAware;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.repository.NoRepositoryBean;

import java.util.List;
import java.util.Optional;

/**
 * Base repository interface for all tenant-aware entities.
 * Ensures that all queries are automatically scoped to the current tenant's organization.
 * 
 * This interface extends MongoRepository and adds tenant-scoped methods.
 * All derived queries and custom queries must include organization filtering.
 */
@NoRepositoryBean
public interface TenantScopedRepository<T extends TenantAware, ID> extends MongoRepository<T, ID> {
    
    /**
     * Find all entities for the current tenant.
     * This method is tenant-scoped and will only return entities belonging to the current organization.
     * 
     * @return List of entities belonging to the current tenant
     */
    List<T> findAllInCurrentTenant();
    
    /**
     * Find an entity by ID, scoped to the current tenant.
     * This prevents cross-tenant data access by ensuring the entity belongs to the current organization.
     * 
     * @param id The entity ID
     * @return Optional containing the entity if found and belongs to current tenant
     */
    Optional<T> findByIdInCurrentTenant(ID id);
    
    /**
     * Check if an entity exists by ID within the current tenant.
     * 
     * @param id The entity ID
     * @return true if entity exists and belongs to current tenant
     */
    boolean existsByIdInCurrentTenant(ID id);
    
    /**
     * Delete an entity by ID, scoped to the current tenant.
     * This prevents cross-tenant data deletion.
     * 
     * @param id The entity ID
     * @return true if entity was deleted, false if not found or doesn't belong to current tenant
     */
    boolean deleteByIdInCurrentTenant(ID id);
    
    /**
     * Count all entities for the current tenant.
     * 
     * @return Number of entities belonging to the current tenant
     */
    long countInCurrentTenant();
}
