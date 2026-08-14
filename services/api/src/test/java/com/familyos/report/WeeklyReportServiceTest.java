package com.familyos.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.familyos.ai.AiStructuredCall;
import com.familyos.ai.AiWriteBoundary;
import com.familyos.ai.PromptLoader;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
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
class WeeklyReportServiceTest {

    @Autowired
    FamilyRepository families;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    WeeklyReportRepository reports;

    private WeeklyReportService service(boolean cloudAllowed) {
        AiStructuredCall ai = AiStructuredCall.forTesting(
                () -> cloudAllowed,
                new PromptLoader("v2"),
                true,
                true,
                ignored -> {
                    throw new AssertionError("model should not be called in fake mode");
                });
        return new WeeklyReportService(
                families, jdbc, reports, "deepseek-chat", ai, AiWriteBoundary.direct(), Clock.systemUTC());
    }

    private Long familyId() {
        return jdbc.queryForObject("SELECT id FROM families LIMIT 1", Long.class);
    }

    private LocalDate someMonday() {
        return LocalDate.of(2026, 8, 3); // Monday
    }

    @Test
    void cloudOffGeneratesStatsOnlyReport() {
        WeeklyReport report = service(false).generate(familyId(), someMonday());

        assertThat(report.id()).isNotNull();
        assertThat(report.weekStart()).isEqualTo(someMonday());
        assertThat(report.narrative()).isNull();
        assertThat(report.modelProvider()).isNull();
        assertThat(report.stats()).isNotNull();
    }

    @Test
    void cloudOnWithFakeModelProducesNarrativeAndUpserts() {
        WeeklyReport first = service(true).generate(familyId(), someMonday());

        assertThat(first.narrative()).isNotNull();
        assertThat(first.narrative().summary()).contains("Fake AI");
        assertThat(first.modelProvider()).isEqualTo("deepseek");
        assertThat(first.promptVersion()).isEqualTo("v1");

        WeeklyReport second = service(true).generate(familyId(), someMonday());
        assertThat(second.id()).isEqualTo(first.id());
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM family_weekly_reports WHERE family_id = ? AND week_start = ?",
                Long.class, familyId(), someMonday())).isEqualTo(1);
    }

    @Test
    void statsCountWeekActivity() {
        Long familyId = familyId();
        LocalDate monday = LocalDate.of(2026, 7, 27);
        jdbc.update(
                "INSERT INTO daily_journals (family_id, journal_date, content) VALUES (?, DATE '2026-07-28', '周报统计测试')",
                familyId);
        jdbc.update(
                """
                INSERT INTO family_tasks (family_id, title, status, source_type, feedback_score, updated_at)
                VALUES (?, '周报统计任务', 'done', 'manual', 4, TIMESTAMPTZ '2026-07-29 10:00:00+00')
                """,
                familyId);

        WeeklyReport report = service(false).generate(familyId, monday);

        assertThat(report.stats().journalEntries()).isGreaterThanOrEqualTo(1);
        assertThat(report.stats().journalDays()).isGreaterThanOrEqualTo(1);
        assertThat(report.stats().tasksCompleted()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void nonMondayWeekStartIsRejected() {
        assertThatThrownBy(() -> service(false).generate(familyId(), LocalDate.of(2026, 8, 4)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void futureWeekIsRejected() {
        LocalDate futureMonday = LocalDate.now().plusDays(14).with(java.time.DayOfWeek.MONDAY);
        assertThatThrownBy(() -> service(false).generate(familyId(), futureMonday))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void historyListsNewestFirstAndDeleteRemoves() {
        service(false).generate(familyId(), LocalDate.of(2026, 7, 20));
        List<WeeklyReport> history = service(false).history(familyId());
        assertThat(history).isNotEmpty();
        assertThat(history.getFirst().weekStart())
                .isAfterOrEqualTo(history.getLast().weekStart());

        service(false).delete(familyId(), LocalDate.of(2026, 7, 20));
        assertThat(reports.findByFamilyIdAndWeekStart(familyId(), LocalDate.of(2026, 7, 20))).isEmpty();
    }

    @Test
    void normalizeRejectsBlankSummary() {
        assertThatThrownBy(() -> WeeklyReportService.normalize(
                new WeeklyReportNarrative(" ", List.of(), List.of(), List.of())))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.AI_PARSE_FAILED);
    }
}
