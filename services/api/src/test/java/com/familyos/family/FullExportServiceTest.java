package com.familyos.family;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class FullExportServiceTest {

    @Autowired
    DataExportService exportService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void exportContainsEveryTableAsPortableJson() throws Exception {
        seedExportFixtures();

        JsonNode root = objectMapper.readTree(exportService.exportFullJson());

        assertThat(root.get("version").asInt()).isEqualTo(1);
        assertThat(root.get("exportedAt").asText()).isNotBlank();
        JsonNode tables = root.get("tables");
        assertThat(tables.size()).isEqualTo(DataExportService.EXPORT_TABLES.size());
        for (String table : DataExportService.EXPORT_TABLES) {
            assertThat(tables.has(table)).as("missing table %s", table).isTrue();
        }

        // pg array and jsonb columns must be converted to portable JSON values.
        JsonNode journal = findByContent(tables.get("daily_journals"), "导出测试日志");
        assertThat(journal.get("tags").isArray()).isTrue();
        JsonNode summary = findByJournalDate(tables.get("ai_summaries"));
        assertThat(summary.get("summary_json").isObject()).isTrue();
        assertThat(summary.get("journal_date").asText()).isEqualTo("2026-08-06");
    }

    private static JsonNode findByContent(JsonNode rows, String content) {
        for (JsonNode row : rows) {
            if (content.equals(row.get("content").asText())) {
                return row;
            }
        }
        throw new AssertionError("fixture journal not found in export");
    }

    private static JsonNode findByJournalDate(JsonNode rows) {
        for (JsonNode row : rows) {
            if ("2026-08-06".equals(row.get("journal_date").asText())) {
                return row;
            }
        }
        throw new AssertionError("fixture summary not found in export");
    }

    private void seedExportFixtures() {
        Long familyId = jdbc.queryForObject("SELECT id FROM families LIMIT 1", Long.class);
        jdbc.update(
                """
                INSERT INTO daily_journals (family_id, journal_date, content, tags)
                VALUES (?, DATE '2026-08-06', '导出测试日志', ARRAY['导出']::TEXT[])
                """,
                familyId);
        jdbc.update(
                """
                INSERT INTO ai_summaries (family_id, journal_date, summary_json, model_provider, model_name, prompt_version)
                VALUES (?, DATE '2026-08-06', '{"risk":[]}'::jsonb, 'deepseek', 'deepseek-chat', 'v2')
                ON CONFLICT (family_id, journal_date) DO NOTHING
                """,
                familyId);
    }
}
