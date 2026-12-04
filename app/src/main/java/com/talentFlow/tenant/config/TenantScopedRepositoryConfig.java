package com.talentFlow.tenant.config;

import com.talentFlow.tenant.repository.TenantScopedRepositoryImpl;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * Configuration to enable tenant-scoped repository base class.
 * This ensures all MongoRepository instances use TenantScopedRepositoryImpl as their base.
 */
@Configuration
@EnableMongoRepositories(
    basePackages = "com.talentFlow",
    repositoryBaseClass = TenantScopedRepositoryImpl.class
)
public class TenantScopedRepositoryConfig {
}
