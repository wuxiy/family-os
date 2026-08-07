package com.familyos.memory;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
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
class MemoryConfirmationTest {
    @Autowired
    MemoryService memoryService;

    @Autowired
    MemoryRepository memories;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void confirmCreatesFamilyMemoryAndMarksCandidateConfirmed() {
        Long familyId = jdbc.queryForObject("SELECT id FROM families LIMIT 1", Long.class);
        Long summaryId = seedSummary(familyId);
        Long candidateId = jdbc.queryForObject(
                """
                INSERT INTO memory_candidates (
                  family_id, source_summary_id, source_id, journal_date, source_journal_ids,
                  title, content, reason, sensitivity_level, status
                ) VALUES (?, ?, ?, ?, ARRAY[101]::BIGINT[], '孩子第一次说谢谢', '孩子主动对妈妈说谢谢。', '值得长期保存', 'normal', 'pending')
                RETURNING id
                """,
                Long.class,
                familyId,
                summaryId,
                summaryId,
                // 2026-06-20: JournalStalePropagationTest seeds the same table
                // with 2026-06-19 in the shared jdbc:tc container database.
                LocalDate.of(2026, 6, 20));

        FamilyMemory created = memoryService.confirm(candidateId);

        assertThat(memories.existsById(created.id())).isTrue();
        String status = jdbc.queryForObject(
                "SELECT status FROM memory_candidates WHERE id = ?",
                String.class,
                candidateId);
        assertThat(status).isEqualTo("confirmed");
    }

    private Long seedSummary(Long familyId) {
        return jdbc.queryForObject(
                """
                INSERT INTO ai_summaries (
                  family_id, journal_date, summary_json, model_provider, model_name, prompt_version, stale
                ) VALUES (?, ?, '{}'::jsonb, 'deepseek', 'deepseek-chat', 'v1', false)
                RETURNING id
                """,
                Long.class,
                familyId,
                LocalDate.of(2026, 6, 20));
    }
}
