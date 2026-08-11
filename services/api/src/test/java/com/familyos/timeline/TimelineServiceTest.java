package com.familyos.timeline;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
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
class TimelineServiceTest {

    /** Fixture dates live in 2020-02 so no other shared-container test data interferes. */
    private static final LocalDate CURSOR = LocalDate.of(2020, 3, 1);

    @Autowired
    TimelineService service;

    @Autowired
    JdbcTemplate jdbc;

    private Long familyId() {
        return jdbc.queryForObject("SELECT id FROM families LIMIT 1", Long.class);
    }

    @Test
    void mergesAllTypesInDateDescendingOrder() {
        seedAllTypes();

        List<TimelineItem> items = service.page(CURSOR, Set.of(), 50).items();
        List<TimelineItem> fixtures = items.stream()
                .filter(item -> item.date().getYear() == 2020 && item.date().getMonthValue() == 2)
                .toList();

        // Same-date ties break by type name: 'report' sorts before 'trip'.
        assertThat(fixtures.stream().map(TimelineItem::type))
                .containsExactly("child_review", "journal", "memory", "report", "trip");
        TimelineItem journal = fixtures.stream()
                .filter(item -> item.type().equals("journal"))
                .findFirst()
                .orElseThrow();
        assertThat(journal.href()).isEqualTo("/journal?date=2020-02-05");
    }

    @Test
    void typeFilterRestrictsResults() {
        seedAllTypes();

        List<TimelineItem> items = service.page(CURSOR, Set.of("memory"), 50).items();

        assertThat(items).isNotEmpty();
        assertThat(items).allMatch(item -> item.type().equals("memory"));
    }

    @Test
    void cursorPaginationHasNoGapsOrDuplicates() {
        Long familyId = familyId();
        // January fixtures keep clear of the merge test's February window.
        for (int day = 10; day <= 14; day++) {
            jdbc.update(
                    "INSERT INTO daily_journals (family_id, journal_date, content) VALUES (?, ?, ?)",
                    familyId, LocalDate.of(2020, 1, day), "TIMELINE翻页" + day);
        }

        List<TimelineItem> first = service.page(LocalDate.of(2020, 2, 1), Set.of("journal"), 2).items();
        TimelineService.TimelinePage firstPage = service.page(LocalDate.of(2020, 2, 1), Set.of("journal"), 2);
        assertThat(firstPage.hasMore()).isTrue();
        assertThat(first).hasSize(2);

        TimelineService.TimelinePage secondPage =
                service.page(firstPage.nextBefore(), Set.of("journal"), 50);
        List<TimelineItem> rest = secondPage.items().stream()
                .filter(item -> item.summary() != null && item.summary().startsWith("TIMELINE翻页"))
                .toList();

        assertThat(rest).hasSize(3);
        assertThat(rest.stream().map(TimelineItem::refId))
                .doesNotContainAnyElementsOf(first.stream().map(TimelineItem::refId).toList());
    }

    @Test
    void cursorPaginationKeepsSameDateTies() {
        Long familyId = familyId();
        for (int index = 0; index < 5; index++) {
            jdbc.update(
                    "INSERT INTO daily_journals (family_id, journal_date, content) VALUES (?, DATE '2020-01-20', ?)",
                    familyId, "TIMELINE同日" + index);
        }

        TimelineService.TimelinePage first = service.page(LocalDate.of(2020, 2, 1), Set.of("journal"), 2);
        TimelineService.TimelinePage second = service.page(first.nextBefore(), Set.of("journal"), 50);
        List<TimelineItem> all = List.of(first.items(), second.items()).stream().flatMap(List::stream).toList();

        assertThat(all.stream().filter(item -> item.summary() != null && item.summary().startsWith("TIMELINE同日")))
                .hasSize(5)
                .extracting(TimelineItem::refId)
                .doesNotHaveDuplicates();
    }

    private void seedAllTypes() {
        Long familyId = familyId();
        if (!jdbc.queryForObject(
                "SELECT count(*) = 0 FROM daily_journals WHERE family_id = ? AND journal_date = DATE '2020-02-05'",
                Boolean.class, familyId)) {
            return; // fixtures already seeded by an earlier test in this JVM
        }
        jdbc.update(
                "INSERT INTO daily_journals (family_id, journal_date, content) VALUES (?, DATE '2020-02-05', 'TIMELINE测试记录')",
                familyId);
        jdbc.update(
                "INSERT INTO family_memories (family_id, title, content, occurred_date) VALUES (?, 'TIMELINE记忆', '内容', DATE '2020-02-04')",
                familyId);
        jdbc.update(
                "INSERT INTO family_trips (family_id, title, destination, start_date, end_date) VALUES (?, 'TIMELINE旅行', '杭州', DATE '2020-02-03', DATE '2020-02-03')",
                familyId);
        jdbc.update(
                """
                INSERT INTO family_weekly_reports (family_id, week_start, stats_json)
                VALUES (?, DATE '2020-02-03', '{}'::jsonb)
                """,
                familyId);
        Long memberId = jdbc.queryForObject(
                "INSERT INTO family_members (family_id, display_name, role) VALUES (?, 'TIMELINE孩子', 'child') RETURNING id",
                Long.class, familyId);
        Long topicId = jdbc.queryForObject(
                "INSERT INTO child_growth_topics (family_id, child_member_id, title) VALUES (?, ?, 'TIMELINE主题') RETURNING id",
                Long.class, familyId, memberId);
        jdbc.update(
                """
                INSERT INTO child_rule_reviews (family_id, topic_id, review_date, summary, tomorrow_action_title)
                VALUES (?, ?, DATE '2020-02-06', 'TIMELINE复盘', '明晚继续')
                """,
                familyId, topicId);
    }
}
