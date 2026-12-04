package com.talentFlow.tenant.repository;

import com.talentFlow.tenant.TenantAware;
import com.talentFlow.tenant.TenantContextHolder;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.repository.query.MongoEntityInformation;
import org.springframework.data.mongodb.repository.support.SimpleMongoRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Base implementation for tenant-scoped repositories.
 * Provides methods that automatically filter by the current tenant's organization.
 * 
 * @param <T> Entity type that implements TenantAware
 * @param <ID> Entity ID type
 */
public class TenantScopedRepositoryImpl<T extends TenantAware, ID> 
        extends SimpleMongoRepository<T, ID> 
        implements TenantScopedRepository<T, ID> {

    private final MongoOperations mongoOperations;
    private final MongoEntityInformation<T, ID> entityInformation;

    public TenantScopedRepositoryImpl(
            MongoEntityInformation<T, ID> metadata,
            MongoOperations mongoOperations) {
        super(metadata, mongoOperations);
        this.mongoOperations = mongoOperations;
        this.entityInformation = metadata;
    }

    @Override
    public List<T> findAllInCurrentTenant() {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            // SUPER_ADMIN: return all (no tenant context)
            return findAll();
        }
        
        Query query = new Query(Criteria.where("organization.$id").is(tenantId));
        return mongoOperations.find(query, entityInformation.getJavaType());
    }

    @Override
    public Optional<T> findByIdInCurrentTenant(ID id) {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            // SUPER_ADMIN: use regular findById
            return findById(id);
        }
        
        Query query = new Query(
            Criteria.where("_id").is(id)
                .and("organization.$id").is(tenantId)
        );
        T entity = mongoOperations.findOne(query, entityInformation.getJavaType());
        return Optional.ofNullable(entity);
    }

    @Override
    public boolean existsByIdInCurrentTenant(ID id) {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            // SUPER_ADMIN: use regular existsById
            return existsById(id);
        }
        
        Query query = new Query(
            Criteria.where("_id").is(id)
                .and("organization.$id").is(tenantId)
        );
        return mongoOperations.exists(query, entityInformation.getJavaType());
    }

    @Override
    public boolean deleteByIdInCurrentTenant(ID id) {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            // SUPER_ADMIN: use regular deleteById
            deleteById(id);
            return true;
        }
        
        Query query = new Query(
            Criteria.where("_id").is(id)
                .and("organization.$id").is(tenantId)
        );
        long deletedCount = mongoOperations.remove(query, entityInformation.getJavaType()).getDeletedCount();
        return deletedCount > 0;
    }

    @Override
    public long countInCurrentTenant() {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            // SUPER_ADMIN: return total count
            return count();
        }
        
        Query query = new Query(Criteria.where("organization.$id").is(tenantId));
        return mongoOperations.count(query, entityInformation.getJavaType());
    }
}
