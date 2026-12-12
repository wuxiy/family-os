package com.familyos.integration.locus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
    "familyos.owner-password=secret",
    "DATABASE_URL=jdbc:tc:postgresql:16-alpine:///familyos",
    "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver"
})
class LocusIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    static final String BASE = "/api/integrations/locus/v1";

    @Test
    void ownerCredentialIsReadOnlyScopedAndRevocable() throws Exception {
        mvc.perform(get(BASE + "/pending-tasks").param("purpose", "display")).andExpect(status().isUnauthorized());
        Cookie session = mvc.perform(post("/api/v1/auth/login").contentType("application/json").content("{\"password\":\"secret\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie("familyos_token");
        mvc.perform(post(BASE + "/credentials").cookie(session)).andExpect(status().isForbidden());
        var issued = mvc.perform(post(BASE + "/credentials").cookie(session).header("X-Locus-Management", "1"))
                .andExpect(status().isCreated()).andExpect(header().string("Cache-Control", "no-store"))
                .andReturn();
        JsonNode body = json.readTree(issued.getResponse().getContentAsString());
        String token = body.path("token").asText(); String subject = body.path("subjectRef").asText();
        assertThat(token).matches("fos_[A-Za-z0-9_-]{43}");
        assertThat(jdbc.queryForObject("SELECT token_hash FROM locus_credentials WHERE subject_ref=?::uuid", String.class, subject)).doesNotContain(token);
        jdbc.update("INSERT INTO family_tasks(family_id,title,description,status,source_type,due_date) VALUES (1,'synthetic task','secret details','pending','manual','2026-12-12')");
        jdbc.update("INSERT INTO family_tasks(family_id,title,status,source_type,feedback_score) VALUES (1,'completed task','done','manual',3)");
        var projection = mvc.perform(get(BASE + "/pending-tasks").param("purpose", "display").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.subjectRef").value(subject))
                .andExpect(jsonPath("$.complete").value(true)).andExpect(jsonPath("$.items[0].title").value("synthetic task"))
                .andExpect(jsonPath("$.items[0].dueDate").value("2026-12-12"))
                .andExpect(jsonPath("$.items[0].modelUse").value("unknown"))
                .andExpect(jsonPath("$.items[0].description").doesNotExist()).andReturn().getResponse().getContentAsString();
        assertThat(projection).doesNotContain("secret details", "completed task");
        int policyRows = jdbc.queryForObject("SELECT count(*) FROM family_settings", Integer.class);
        mvc.perform(get(BASE + "/pending-tasks").param("purpose", "model").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM family_settings", Integer.class)).isEqualTo(policyRows);
        mvc.perform(get(BASE + "/pending-tasks").param("purpose", "display").param("familyId", "2").header("Authorization", "Bearer " + token)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/tasks").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/tasks").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        jdbc.update("INSERT INTO family_tasks(family_id,title,status,source_type) SELECT 1, 'synthetic overflow', 'pending', 'manual' FROM generate_series(1,1000)");
        mvc.perform(get(BASE + "/pending-tasks").param("purpose", "display").header("Authorization", "Bearer " + token))
                .andExpect(status().isPayloadTooLarge()).andExpect(jsonPath("$.code").value("RESULT_TOO_LARGE"));
        long id = jdbc.queryForObject("SELECT id FROM locus_credentials WHERE subject_ref=?::uuid", Long.class, subject);
        mvc.perform(post(BASE + "/credentials/" + id + "/revoke").cookie(session).header("X-Locus-Management", "1")).andExpect(status().isNoContent());
        mvc.perform(get(BASE + "/pending-tasks").param("purpose", "display").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }
}
