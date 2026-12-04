package com.talentFlow.admin.infrastructure.repository;

import com.talentFlow.admin.domain.AdminAuditLog;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Repository
@RequiredArgsConstructor
public class AdminAuditLogRepositoryImpl implements AdminAuditLogRepositoryCustom {

    static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "createdAt");

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<AdminAuditLog> search(AuditLogFilter filter, Pageable pageable) {
        // TenantScopedQueryAspect appends the tenant criterion to the Query instance it receives,
        // so the find and count calls each get their own freshly built Query.
        Query pageQuery = buildQuery(filter).with(pageable);
        if (pageable.getSort().isUnsorted()) {
            pageQuery.with(DEFAULT_SORT);
        }
        List<AdminAuditLog> content = mongoTemplate.find(pageQuery, AdminAuditLog.class);
        long total = mongoTemplate.count(buildQuery(filter), AdminAuditLog.class);
        return new PageImpl<>(content, pageable, total);
    }

    static Query buildQuery(AuditLogFilter filter) {
        List<Criteria> criteria = new ArrayList<>();
        if (filter.actorUserId() != null) {
            criteria.add(Criteria.where("actorUser.$id").is(filter.actorUserId()));
        }
        if (hasText(filter.action())) {
            criteria.add(Criteria.where("action").regex(exactIgnoreCase(filter.action())));
        }
        if (hasText(filter.resourceType())) {
            criteria.add(Criteria.where("resourceType").regex(exactIgnoreCase(filter.resourceType())));
        }
        if (filter.resourceId() != null) {
            criteria.add(Criteria.where("resourceId").is(filter.resourceId()));
        }
        if (filter.from() != null || filter.to() != null) {
            Criteria createdAt = Criteria.where("createdAt");
            if (filter.from() != null) {
                createdAt = createdAt.gte(filter.from());
            }
            if (filter.to() != null) {
                createdAt = createdAt.lte(filter.to());
            }
            criteria.add(createdAt);
        }

        Query query = new Query();
        if (!criteria.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(criteria));
        }
        return query;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** Case-insensitive exact match; user input is quoted so it can never act as a regex. */
    private static Pattern exactIgnoreCase(String value) {
        return Pattern.compile("^" + Pattern.quote(value.trim()) + "$", Pattern.CASE_INSENSITIVE);
    }
}
