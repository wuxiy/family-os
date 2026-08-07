package com.familyos.journal;

import static org.assertj.core.api.Assertions.assertThat;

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
class JournalStalePropagationTest {
    @Autowired
    JournalService journals;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void creatingJournalMarksExistingSummaryStale() {
        Long familyId = jdbc.queryForObject("SELECT id FROM families LIMIT 1", Long.class);
        LocalDate today = LocalDate.of(2026, 6, 19);
        jdbc.update("""
                        INSERT INTO ai_summaries
                        (family_id, journal_date, summary_json, model_provider, model_name, prompt_version, stale)
                        VALUES (?, ?, '{}'::jsonb, 'deepseek', 'deepseek-chat', 'v1', false)
                        """,
                familyId, today);

        journals.create(familyId, new JournalRequest(today, null, "孩子今天说谢谢",
                List.of(), List.of("育儿"), "happy", false, "第一次说谢谢", null,
                "normal", true, true));

        Boolean stale = jdbc.queryForObject(
                "SELECT stale FROM ai_summaries WHERE family_id = ? AND journal_date = ?",
                Boolean.class,
                familyId,
                today);
        assertThat(stale).isTrue();
    }
}
