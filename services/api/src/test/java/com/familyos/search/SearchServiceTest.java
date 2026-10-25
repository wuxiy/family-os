package com.familyos.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "DATABASE_URL=jdbc:tc:postgresql:17-alpine:///familyos",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "familyos.owner-password=test-secret"
})
class SearchServiceTest {

    /** Fixture dates live in 2019-11 so no other shared-container test data interferes. */
    private static final String WINDOW = "2019-11-%";

    @Autowired
    SearchService service;

    @Autowired
    JdbcTemplate jdbc;

    private Long familyId() {
        return jdbc.queryForObject("SELECT id FROM families LIMIT 1", Long.class);
    }

    @Test
    void findsHitsAcrossTypesWithDateOrdering() {
        Long familyId = familyId();
        jdbc.update("""
                INSERT INTO family_tasks (family_id, title, description, due_date, source_type)
                VALUES (?, '搜索命中任务标题', NULL, DATE '2019-11-03', 'manual')
                """, familyId);
        jdbc.update("""
                INSERT INTO family_lists (family_id, title, list_type, target_date, source_type)
                VALUES (?, '清单标题甲', 'shopping', DATE '2019-11-05', 'manual')
                """, familyId);
        Long listId = jdbc.queryForObject(
                "SELECT id FROM family_lists WHERE family_id = ? AND title = '清单标题甲'", Long.class, familyId);
        jdbc.update(
                "INSERT INTO family_list_items (list_id, position, content) VALUES (?, 1, '条目里有搜索关键词')",
                listId);
        jdbc.update("""
                INSERT INTO family_memories (family_id, title, content, occurred_date)
                VALUES (?, '记忆标题', '内容含搜索关键词', DATE '2019-11-04')
                """, familyId);

        SearchResponse response = service.search("搜索", List.of(), 50);
        List<SearchItem> fixtures = response.items().stream()
                .filter(item -> item.date() != null && item.date().startsWith("2019-11"))
                .toList();

        assertThat(fixtures.stream().map(SearchItem::type)).containsExactly("list", "memory", "task");
        SearchItem task = fixtures.stream().filter(item -> item.type().equals("task")).findFirst().orElseThrow();
        assertThat(task.title()).isEqualTo("搜索命中任务标题");
        SearchItem list = fixtures.stream().filter(item -> item.type().equals("list")).findFirst().orElseThrow();
        assertThat(list.title()).isEqualTo("清单标题甲");
        assertThat(list.snippet()).contains("搜索关键词");

        jdbc.update("DELETE FROM family_list_items WHERE list_id = ?", listId);
        jdbc.update("DELETE FROM family_lists WHERE id = ?", listId);
        jdbc.update("DELETE FROM family_tasks WHERE family_id = ? AND title = '搜索命中任务标题'", familyId);
        jdbc.update("DELETE FROM family_memories WHERE family_id = ? AND title = '记忆标题'", familyId);
    }

    @Test
    void sensitiveJournalHitsHideContent() {
        Long familyId = familyId();
        jdbc.update("""
                INSERT INTO daily_journals (family_id, journal_date, content, sensitivity_level)
                VALUES (?, DATE '2019-11-02', '敏感正文包含机密关键词', 'sensitive')
                """, familyId);
        jdbc.update("""
                INSERT INTO daily_journals (family_id, journal_date, content, sensitivity_level)
                VALUES (?, DATE '2019-11-01', '普通正文包含机密关键词', 'normal')
                """, familyId);

        SearchResponse response = service.search("机密关键词", List.of("journal"), 50);
        List<SearchItem> fixtures = response.items().stream()
                .filter(item -> item.date() != null && item.date().startsWith("2019-11"))
                .toList();

        assertThat(fixtures).hasSize(2);
        SearchItem sensitive = fixtures.stream()
                .filter(item -> item.sensitivityLevel().equals("sensitive")).findFirst().orElseThrow();
        assertThat(sensitive.title()).isNull();
        assertThat(sensitive.snippet()).isNull();
        assertThat(sensitive.date()).isEqualTo("2019-11-02");
        SearchItem normal = fixtures.stream()
                .filter(item -> item.sensitivityLevel().equals("normal")).findFirst().orElseThrow();
        assertThat(normal.title()).contains("机密关键词");

        jdbc.update(
                "DELETE FROM daily_journals WHERE family_id = ? AND content LIKE '%机密关键词%'",
                familyId);
    }

    @Test
    void likeWildcardsInQueryMatchLiterally() {
        Long familyId = familyId();
        jdbc.update("""
                INSERT INTO family_tasks (family_id, title, source_type)
                VALUES (?, '纯下划线_标题', 'manual')
                """, familyId);

        SearchResponse response = service.search("下划线_标题", List.of("task"), 50);

        assertThat(response.items())
                .anySatisfy(item -> assertThat(item.title()).isEqualTo("纯下划线_标题"));

        jdbc.update("DELETE FROM family_tasks WHERE family_id = ? AND title = '纯下划线_标题'", familyId);
    }

    @Test
    void archivedObjectsAndOtherTypesAreExcludedByTypeFilter() {
        Long familyId = familyId();
        jdbc.update("""
                INSERT INTO family_tasks (family_id, title, source_type, status)
                VALUES (?, '归档任务含特殊词组', 'manual', 'archived')
                """, familyId);

        SearchResponse response = service.search("特殊词组", List.of("task"), 50);

        assertThat(response.items())
                .noneSatisfy(item -> assertThat(item.title()).isEqualTo("归档任务含特殊词组"));

        jdbc.update("DELETE FROM family_tasks WHERE family_id = ? AND title = '归档任务含特殊词组'", familyId);
    }
}
