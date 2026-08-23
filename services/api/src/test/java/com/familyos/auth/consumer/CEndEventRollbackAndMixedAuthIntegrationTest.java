package com.familyos.auth.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.familyos.activity.ActivityEventService;
import com.familyos.journal.SuggestionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * CEND-AUD-007：M5 证据补齐。
 *
 * 1. 故障注入：事件写入失败或业务链第二步失败时，业务表与事件表都不留
 *    半成品（同事务回滚）。
 * 2. 同一请求同时携带 Owner Cookie 与 member header 时的主体解析优先级：
 *    header 令牌优先；无效 header 不回退 Cookie。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "familyos.owner-password=secret",
        "familyos.c-end.enabled=true",
        "familyos.c-end.wechat.fake-enabled=true",
        "familyos.c-end.invite.pepper=test-pepper-0123456789abcdef",
        "spring.profiles.active=test",
        "DATABASE_URL=jdbc:tc:postgresql:17-alpine:///familyos",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver"
})
class CEndEventRollbackAndMixedAuthIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoSpyBean
    ActivityEventService events;

    @MockitoSpyBean
    SuggestionRepository suggestions;

    @BeforeEach
    void cleanData() {
        if (cn.dev33.satoken.stp.StpUtil.isDisable("owner")) {
            cn.dev33.satoken.stp.StpUtil.untieDisable("owner");
        }
        jdbc.update("DELETE FROM family_activity_events");
        jdbc.update("DELETE FROM family_invite_codes");
        jdbc.update("DELETE FROM account_identities");
        jdbc.update("DELETE FROM member_accounts");
        jdbc.update("DELETE FROM daily_journals WHERE content LIKE '回滚记录%'");
        jdbc.update("DELETE FROM family_tasks WHERE title LIKE '回滚任务%'");
        jdbc.update("DELETE FROM ai_suggestions WHERE title = '回滚建议'");
        jdbc.update("DELETE FROM ai_summaries WHERE model_provider = 'fake'");
        jdbc.update("DELETE FROM family_members WHERE display_name = '回滚妈妈'");
    }

    @Test
    void eventWriteFailureRollsBackBusinessWrite() throws Exception {
        String token = joinMember("rollback-event");
        Mockito.doThrow(new RuntimeException("event sink down"))
                .when(events).record(any(), any(), eq("journal.created"), anyString(), anyString(), any());

        mvc.perform(post("/api/v1/journals").header("familyos_token", token)
                        .contentType("application/json")
                        .content("{\"journalDate\":\"2026-08-24\",\"authorMemberId\":null,"
                                + "\"content\":\"回滚记录：事件失败\",\"involvedMemberIds\":[],\"tags\":[],"
                                + "\"hasConflict\":false,\"aiAllowed\":true}"))
                .andExpect(status().isInternalServerError());

        Integer journalCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM daily_journals WHERE content LIKE '回滚记录%'", Integer.class);
        assertThat(journalCount).isZero();
        Integer eventCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM family_activity_events WHERE entity_type = 'journal'", Integer.class);
        assertThat(eventCount).isZero();
    }

    @Test
    void secondBusinessWriteFailureRollsBackTaskFinishAndEvent() throws Exception {
        String token = joinMember("rollback-business");
        long taskId = createSuggestionBackedTask(token);

        // 业务链：任务终态写入 → 建议状态同步（此处注入失败）→ 事件。
        Mockito.doThrow(new RuntimeException("suggestion store down"))
                .when(suggestions).save(any());

        mvc.perform(post("/api/v1/tasks/" + taskId + "/complete").header("familyos_token", token)
                        .contentType("application/json").content("{\"feedbackScore\":5}"))
                .andExpect(status().isInternalServerError());

        String taskStatus = jdbc.queryForObject(
                "SELECT status FROM family_tasks WHERE id = " + taskId, String.class);
        assertThat(taskStatus).isEqualTo("pending");
        // 建任务本身会写 task.created_from_suggestion；终态事件必须为 0。
        Integer terminalEvents = jdbc.queryForObject(
                "SELECT COUNT(*) FROM family_activity_events WHERE entity_type = 'task' AND entity_id = '"
                        + taskId + "' AND event_type IN ('task.completed', 'task.skipped')",
                Integer.class);
        assertThat(terminalEvents).isZero();
    }

    @Test
    void mixedCookieAndHeaderResolvesHeaderFirst() throws Exception {
        jakarta.servlet.http.Cookie ownerCookie = ownerLogin();
        Long memberId = createMember(ownerCookie, "回滚妈妈");
        String token = joinMember(memberId, "mixed-auth");

        // 同一请求携带 Owner Cookie + member header → 按 member 主体解析。
        mvc.perform(get("/api/v1/c/auth/me").cookie(ownerCookie).header("familyos_token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.member.displayName").value("回滚妈妈"));

        // member 主体下 Owner-only 接口仍 403：混合凭证不产生权限叠加。
        mvc.perform(get("/api/v1/invite-codes").cookie(ownerCookie).header("familyos_token", token))
                .andExpect(status().isForbidden());

        // 无效 header 不回退到有效 Owner Cookie：header 优先即整体拒绝。
        mvc.perform(get("/api/v1/c/auth/me").cookie(ownerCookie).header("familyos_token", "invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    // ---- helpers ----

    private jakarta.servlet.http.Cookie ownerLogin() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json").content("{\"password\":\"secret\"}"))
                .andExpect(status().isOk()).andReturn();
        jakarta.servlet.http.Cookie cookie = result.getResponse().getCookie("familyos_token");
        assertThat(cookie).isNotNull();
        return cookie;
    }

    private Long createMember(jakarta.servlet.http.Cookie ownerCookie, String name) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/members").cookie(ownerCookie)
                        .contentType("application/json")
                        .content("{\"displayName\":\"" + name + "\",\"role\":\"mother\"}"))
                .andExpect(status().isOk()).andReturn();
        return com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String joinMember(Long memberId, String wechatCode) throws Exception {
        jakarta.servlet.http.Cookie ownerCookie = ownerLogin();
        MvcResult invite = mvc.perform(post("/api/v1/invite-codes").cookie(ownerCookie)
                        .contentType("application/json").content("{\"memberId\":" + memberId + "}"))
                .andExpect(status().isOk()).andReturn();
        String code = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(invite.getResponse().getContentAsString()).get("code").asText();
        return joinWithCode(code, wechatCode);
    }

    private String joinMember(String wechatCode) throws Exception {
        jakarta.servlet.http.Cookie ownerCookie = ownerLogin();
        Long memberId = createMember(ownerCookie, "回滚妈妈");
        return joinMember(memberId, wechatCode);
    }

    private String joinWithCode(String code, String wechatCode) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/c/auth/join")
                        .contentType("application/json")
                        .content("{\"inviteCode\":\"" + code + "\",\"wechatCode\":\"" + wechatCode + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private long createSuggestionBackedTask(String token) throws Exception {
        Long summaryId = jdbc.queryForObject(
                "INSERT INTO ai_summaries (family_id, journal_date, summary_json, model_provider, model_name, prompt_version) "
                        + "VALUES (1, CURRENT_DATE, '{}'::jsonb, 'fake', 'fake', 'v2') RETURNING id",
                Long.class);
        Long suggestionId = jdbc.queryForObject(
                "INSERT INTO ai_suggestions (family_id, source_summary_id, for_date, title, reason, status, created_at, updated_at) "
                        + "VALUES (1, " + summaryId + ", CURRENT_DATE, '回滚建议', '理由', 'pending', now(), now()) RETURNING id",
                Long.class);
        MvcResult taskResult = mvc.perform(post("/api/v1/tasks").header("familyos_token", token)
                        .contentType("application/json")
                        .content("{\"title\":\"回滚任务\",\"sourceType\":\"ai_suggestion\",\"sourceId\":"
                                + suggestionId + "}"))
                .andExpect(status().isOk()).andReturn();
        return com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(taskResult.getResponse().getContentAsString()).get("id").asLong();
    }
}
