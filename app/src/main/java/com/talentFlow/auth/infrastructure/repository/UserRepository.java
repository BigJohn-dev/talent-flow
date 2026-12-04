package com.talentFlow.auth.infrastructure.repository;

import com.talentFlow.auth.domain.User;
import com.talentFlow.auth.domain.enums.RoleName;
import com.talentFlow.auth.domain.enums.UserStatus;
import com.talentFlow.tenant.repository.TenantScopedRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends TenantScopedRepository<User, UUID>, UserRepositoryCustom {

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    // Legacy methods for SUPER_ADMIN (no tenant filter) - kept for backward compatibility
    Page<User> findByStatus(UserStatus status, Pageable pageable);
    Page<User> findByRole(RoleName role, Pageable pageable);
    Page<User> findByRoleAndStatus(RoleName role, UserStatus status, Pageable pageable);

    @Query("""
            { $or: [
              { email: { $regex: ?0, $options: 'i' } },
              { firstName: { $regex: ?0, $options: 'i' } },
              { lastName: { $regex: ?0, $options: 'i' } }
            ] }
            """)
    Page<User> searchByQuery(String query, Pageable pageable);

    @Query("""
            { role: ?0, $or: [
              { email: { $regex: ?1, $options: 'i' } },
              { firstName: { $regex: ?1, $options: 'i' } },
              { lastName: { $regex: ?1, $options: 'i' } }
            ] }
            """)
    Page<User> searchByRoleAndQuery(RoleName role, String query, Pageable pageable);

    @Query("""
            { role: ?0, status: ?1, $or: [
              { email: { $regex: ?2, $options: 'i' } },
              { firstName: { $regex: ?2, $options: 'i' } },
              { lastName: { $regex: ?2, $options: 'i' } }
            ] }
            """)
    Page<User> searchByRoleAndStatusAndQuery(RoleName role, UserStatus status, String query, Pageable pageable);

    @Query("""
            { status: 'ACTIVE', $or: [
              { email: { $regex: ?0, $options: 'i' } },
              { firstName: { $regex: ?0, $options: 'i' } },
              { lastName: { $regex: ?0, $options: 'i' } }
            ] }
            """)
    Page<User> searchActiveUsersByQuery(String query, Pageable pageable);

    // Tenant-scoped query methods - organization filter is explicitly added
    @Query("{ 'organization.$id': ?0, 'status': ?1 }")
    Page<User> findByOrganizationIdAndStatus(UUID organizationId, UserStatus status, Pageable pageable);

    @Query("{ 'organization.$id': ?0, 'role': ?1 }")
    Page<User> findByOrganizationIdAndRole(UUID organizationId, RoleName role, Pageable pageable);

    @Query("{ 'organization.$id': ?0, 'role': ?1, 'status': ?2 }")
    Page<User> findByOrganizationIdAndRoleAndStatus(UUID organizationId, RoleName role, UserStatus status, Pageable pageable);

    @Query("""
            { 'organization.$id': ?0, $or: [
              { email: { $regex: ?1, $options: 'i' } },
              { firstName: { $regex: ?1, $options: 'i' } },
              { lastName: { $regex: ?1, $options: 'i' } }
            ] }
            """)
    Page<User> searchByOrganizationIdAndQuery(UUID organizationId, String query, Pageable pageable);

    @Query("""
            { 'organization.$id': ?0, role: ?1, $or: [
              { email: { $regex: ?2, $options: 'i' } },
              { firstName: { $regex: ?2, $options: 'i' } },
              { lastName: { $regex: ?2, $options: 'i' } }
            ] }
            """)
    Page<User> searchByOrganizationIdAndRoleAndQuery(UUID organizationId, RoleName role, String query, Pageable pageable);

    @Query("""
            { 'organization.$id': ?0, role: ?1, status: ?2, $or: [
              { email: { $regex: ?3, $options: 'i' } },
              { firstName: { $regex: ?3, $options: 'i' } },
              { lastName: { $regex: ?3, $options: 'i' } }
            ] }
            """)
    Page<User> searchByOrganizationIdAndRoleAndStatusAndQuery(UUID organizationId, RoleName role, UserStatus status, String query, Pageable pageable);

    @Query("""
            { 'organization.$id': ?0, status: 'ACTIVE', $or: [
              { email: { $regex: ?1, $options: 'i' } },
              { firstName: { $regex: ?1, $options: 'i' } },
              { lastName: { $regex: ?1, $options: 'i' } }
            ] }
            """)
    Page<User> searchActiveUsersByOrganizationIdAndQuery(UUID organizationId, String query, Pageable pageable);
}