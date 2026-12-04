package com.talentFlow.admin.infrastructure.repository;

import com.talentFlow.admin.domain.AdminAuditLog;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminAuditLogRepositoryImplTest {

    private static final AuditLogFilter NO_FILTER = new AuditLogFilter(null, null, null, null, null, null);

    @SuppressWarnings("unchecked")
    private static List<Document> andClauses(Query query) {
        return (List<Document>) query.getQueryObject().get("$and");
    }

    @Test
    void emptyFilterMatchesEverything() {
        assertThat(AdminAuditLogRepositoryImpl.buildQuery(NO_FILTER).getQueryObject()).isEmpty();
    }

    @Test
    void allFiltersAreCombinedWithAnd() {
        UUID actorId = UUID.randomUUID();
        UUID resourceId = UUID.randomUUID();
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 2, 1, 0, 0);

        Query query = AdminAuditLogRepositoryImpl.buildQuery(
                new AuditLogFilter(actorId, "user_status_updated", "user", resourceId, from, to));

        List<Document> clauses = andClauses(query);
        assertThat(clauses).hasSize(5);
        assertThat(clauses.get(0)).containsEntry("actorUser.$id", actorId);
        Pattern action = (Pattern) clauses.get(1).get("action");
        assertThat(action.matcher("USER_STATUS_UPDATED").matches()).isTrue();
        assertThat(action.matcher("USER_STATUS_UPDATED_EXTRA").matches()).isFalse();
        Pattern resourceType = (Pattern) clauses.get(2).get("resourceType");
        assertThat(resourceType.matcher("USER").matches()).isTrue();
        assertThat(clauses.get(3)).containsEntry("resourceId", resourceId);
        Document createdAt = (Document) clauses.get(4).get("createdAt");
        assertThat(createdAt).containsEntry("$gte", from).containsEntry("$lte", to);
    }

    @Test
    void userInputIsMatchedLiterallyNotAsRegex() {
        Query query = AdminAuditLogRepositoryImpl.buildQuery(
                new AuditLogFilter(null, ".*", null, null, null, null));

        Pattern action = (Pattern) andClauses(query).get(0).get("action");
        assertThat(action.matcher("USER_DEACTIVATED").matches()).isFalse();
        assertThat(action.matcher(".*").matches()).isTrue();
    }

    @Test
    void searchUsesSeparateQueriesForPageAndCountAndSortsNewestFirstByDefault() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        when(mongoTemplate.find(any(Query.class), eq(AdminAuditLog.class))).thenReturn(List.of(new AdminAuditLog()));
        when(mongoTemplate.count(any(Query.class), eq(AdminAuditLog.class))).thenReturn(42L);

        var page = new AdminAuditLogRepositoryImpl(mongoTemplate).search(NO_FILTER, PageRequest.of(2, 10));

        ArgumentCaptor<Query> findQuery = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Query> countQuery = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(findQuery.capture(), eq(AdminAuditLog.class));
        verify(mongoTemplate).count(countQuery.capture(), eq(AdminAuditLog.class));

        // TenantScopedQueryAspect mutates the Query it receives, so the two must never be shared.
        assertThat(findQuery.getValue()).isNotSameAs(countQuery.getValue());
        assertThat(findQuery.getValue().getSkip()).isEqualTo(20);
        assertThat(findQuery.getValue().getLimit()).isEqualTo(10);
        assertThat(findQuery.getValue().getSortObject()).containsEntry("createdAt", -1);
        assertThat(page.getTotalElements()).isEqualTo(42L);
        assertThat(page.getContent()).hasSize(1);
    }

    @Test
    void searchKeepsRequestedSort() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);

        new AdminAuditLogRepositoryImpl(mongoTemplate)
                .search(NO_FILTER, PageRequest.of(0, 5, Sort.by(Sort.Direction.ASC, "action")));

        ArgumentCaptor<Query> findQuery = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(findQuery.capture(), eq(AdminAuditLog.class));
        assertThat(findQuery.getValue().getSortObject()).containsEntry("action", 1).doesNotContainKey("createdAt");
    }
}
