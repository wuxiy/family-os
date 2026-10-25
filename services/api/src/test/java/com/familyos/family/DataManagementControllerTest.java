package com.familyos.family;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DataManagementControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    @Order(1)
    void wrongPasswordReturns401() throws Exception {
        mvc.perform(post("/api/v1/families/me/data-deletion")
                        .contentType("application/json")
                        .content("{\"password\":\"nope\",\"confirmation\":\"删除全部数据\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(2)
    void wrongConfirmationReturns400() throws Exception {
        mvc.perform(post("/api/v1/families/me/data-deletion")
                        .contentType("application/json")
                        .content("{\"password\":\"test-secret\",\"confirmation\":\"删除\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(3)
    void confirmedDeletionEmptiesBusinessTablesAndKeepsFamilyShell() throws Exception {
        seedMemberAndJournal();

        mvc.perform(post("/api/v1/families/me/data-deletion")
                        .contentType("application/json")
                        .content("{\"password\":\"test-secret\",\"confirmation\":\"删除全部数据\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));

        assertThat(count("daily_journals")).isZero();
        assertThat(count("family_members")).isZero();
        assertThat(count("family_tasks")).isZero();
        assertThat(count("family_weekly_reports")).isZero();
        assertThat(count("family_settings")).isZero();
        assertThat(count("family_list_templates")).isZero();
        assertThat(count("families")).isEqualTo(1);
    }

    @Test
    @Order(4)
    void deletionOnEmptyDatabaseIsIdempotent() throws Exception {
        mvc.perform(post("/api/v1/families/me/data-deletion")
                        .contentType("application/json")
                        .content("{\"password\":\"test-secret\",\"confirmation\":\"删除全部数据\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
    }

    private void seedMemberAndJournal() {
        Long familyId = jdbc.queryForObject("SELECT id FROM families LIMIT 1", Long.class);
        Long memberId = jdbc.queryForObject(
                "INSERT INTO family_members (family_id, display_name, role) VALUES (?, '删除测试成员', 'other') RETURNING id",
                Long.class, familyId);
        jdbc.update(
                "INSERT INTO daily_journals (family_id, author_member_id, journal_date, content) VALUES (?, ?, CURRENT_DATE, '待删除')",
                familyId, memberId);
        jdbc.update(
                "INSERT INTO family_list_templates (family_id, title, list_type, items) VALUES (?, '待删除模板', 'shopping', ARRAY['条目'])",
                familyId);
    }

    private long count(String table) {
        Long count = jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
        return count == null ? -1 : count;
    }
}
