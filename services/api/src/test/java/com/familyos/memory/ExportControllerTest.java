package com.familyos.memory;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "DATABASE_URL=jdbc:tc:postgresql:17-alpine:///familyos",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "familyos.owner-password=test-secret"
})
class ExportControllerTest {
    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void monthlyExportReturnsMarkdown() throws Exception {
        Long familyId = jdbc.queryForObject("SELECT id FROM families LIMIT 1", Long.class);
        jdbc.update(
                """
                INSERT INTO daily_journals (
                  family_id, journal_date, content, tags, involved_member_ids, mood,
                  sensitivity_level, ai_allowed, memory_candidate_allowed
                ) VALUES (?, ?, '孩子今天主动说谢谢', ARRAY['育儿','记忆']::TEXT[], ARRAY[]::BIGINT[], 'happy',
                  'normal', true, true)
                """,
                familyId,
                LocalDate.of(2026, 6, 19));

        mvc.perform(get("/api/v1/export/monthly").param("month", "2026-06"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.valueOf("text/markdown")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("familyos-2026-06.md")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("# 2026-06 家庭记录")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("孩子今天主动说谢谢")));
    }
}
