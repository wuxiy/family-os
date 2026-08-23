package com.familyos.auth.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.familyos.auth.invite.JoinAttemptGuard;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * C 端第一期核心闭环集成测试：认证（公开路径/401/403）、邀请码（签发/核销/
 * 幂等/限流/撤销）、member 白名单默认拒绝、记录归属、操作事件与
 * GET /journals/{id} 契约。假模式 + test profile（CEndConfigValidator 仅允许
 * local/test 开启假模式）。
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
class CEndPhase1IntegrationTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JoinAttemptGuard joinGuard;

    @BeforeEach
    void cleanCEndData() {
        // 其他测试类（AuthControllerTest）触发的 owner 账号锁在同一 JVM 内跨上下文残留。
        if (cn.dev33.satoken.stp.StpUtil.isDisable("owner")) {
            cn.dev33.satoken.stp.StpUtil.untieDisable("owner");
        }
        jdbc.update("DELETE FROM family_activity_events");
        jdbc.update("DELETE FROM family_invite_codes");
        jdbc.update("DELETE FROM account_identities");
        jdbc.update("DELETE FROM member_accounts");
        jdbc.update("DELETE FROM daily_journals WHERE content LIKE '记录内容%'");
        jdbc.update("DELETE FROM family_tasks WHERE title LIKE '带娃%'");
        jdbc.update("DELETE FROM memory_candidates WHERE title = '候选标题'");
        jdbc.update("DELETE FROM ai_summaries WHERE model_provider = 'fake'");
        jdbc.update("DELETE FROM family_members WHERE display_name LIKE '%妈妈' OR display_name = '另一位'");
        clearGuard();
    }

    private void clearGuard() {
        try {
            java.lang.reflect.Field field = JoinAttemptGuard.class.getDeclaredField("attempts");
            field.setAccessible(true);
            ((java.util.concurrent.ConcurrentHashMap<?, ?>) field.get(joinGuard)).clear();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void anonymousAccessRules() throws Exception {
        // 匿名只放行两个公开端点；/me 与 /logout 未登录返回 401。
        mvc.perform(get("/api/v1/c/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/c/auth/logout")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/c/auth/wechat-login")
                        .contentType("application/json").content("{\"code\":\"nobody\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("JOIN_REQUIRED"));
        mvc.perform(post("/api/v1/c/auth/join")
                        .contentType("application/json")
                        .content("{\"inviteCode\":\"AAAAAAAA\",\"wechatCode\":\"nobody\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVITE_UNAVAILABLE"));
    }

    @Test
    void joinLoginLoopAndMemberWhitelist() throws Exception {
        jakarta.servlet.http.Cookie ownerCookie = ownerLogin();
        // CEND-AUD-002：可用性来源端点常驻注册，开启时返回 true。
        mvc.perform(get("/api/v1/features").cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cEndEnabled").value(true));
        Long memberId = createMember(ownerCookie, "白名单妈妈", "mother");
        String code = createInviteCode(ownerCookie, memberId);

        // 首次登录未绑定 → JOIN_REQUIRED，不自动重试
        mvc.perform(post("/api/v1/c/auth/wechat-login")
                        .contentType("application/json").content("{\"code\":\"wl-mama\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("JOIN_REQUIRED"));

        // 邀请码加入 → 签发 member 令牌（familyos_token 头生效）
        String token = joinWithCode(code, "wl-mama");
        mvc.perform(get("/api/v1/c/auth/me").header("familyos_token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.member.displayName").value("白名单妈妈"))
                .andExpect(jsonPath("$.family.name").value("我的家庭"));

        // 再次登录已绑定身份：直接恢复，不重复消耗邀请码
        mvc.perform(post("/api/v1/c/auth/wechat-login")
                        .contentType("application/json").content("{\"code\":\"wl-mama\"}"))
                .andExpect(status().isOk());

        // Owner-only 接口对 member 一律 403，不改写为 404/200
        assertThat(statusOf(get("/api/v1/invite-codes"), token)).isEqualTo(403);
        assertThat(statusOf(post("/api/v1/invite-codes")
                .contentType("application/json").content("{\"memberId\":" + memberId + "}"), token)).isEqualTo(403);
        assertThat(statusOf(get("/api/v1/export/full"), token)).isEqualTo(403);
        assertThat(statusOf(post("/api/v1/families/me/data-deletion")
                .contentType("application/json").content("{\"password\":\"x\",\"confirmation\":\"y\"}"), token))
                .isEqualTo(403);
        assertThat(statusOf(put("/api/v1/families/me")
                .contentType("application/json").content("{\"name\":\"hack\"}"), token)).isEqualTo(403);
        assertThat(statusOf(post("/api/v1/members")
                .contentType("application/json").content("{\"displayName\":\"x\",\"role\":\"other\"}"), token))
                .isEqualTo(403);
        assertThat(statusOf(put("/api/v1/ai/settings/cloud-permission")
                .contentType("application/json").content("{\"allowed\":false}"), token)).isEqualTo(403);
        assertThat(statusOf(get("/api/v1/ai/settings"), token)).isEqualTo(403);
        // 白名单外路径默认拒绝
        assertThat(statusOf(get("/api/v1/timeline"), token)).isEqualTo(403);
        assertThat(statusOf(get("/api/v1/tasks/1"), token)).isEqualTo(403);

        // 白名单正例
        mvc.perform(get("/api/v1/members").header("familyos_token", token)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/c/ai-status").header("familyos_token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cloudAllowed").exists())
                .andExpect(jsonPath("$.providerDisplayName").value("DeepSeek"));
        mvc.perform(get("/api/v1/tasks?scope=today").header("familyos_token", token)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/tasks?scope=overdue").header("familyos_token", token)).andExpect(status().isOk());
        // GET /tasks 缺少受限 scope → 403
        assertThat(statusOf(get("/api/v1/tasks"), token)).isEqualTo(403);

        // Owner 会话与 member 会话独立互不影响
        mvc.perform(get("/api/v1/invite-codes").cookie(ownerCookie)).andExpect(status().isOk());

        // 退出登录后令牌失效
        mvc.perform(post("/api/v1/c/auth/logout").header("familyos_token", token)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/c/auth/me").header("familyos_token", token)).andExpect(status().isUnauthorized());
        // Owner 会话访问 C 端 /me → 403（已登录但非成员）
        mvc.perform(get("/api/v1/c/auth/me").cookie(ownerCookie)).andExpect(status().isForbidden());
    }

    @Test
    void journalOwnershipAndEvents() throws Exception {
        jakarta.servlet.http.Cookie ownerCookie = ownerLogin();
        Long mamaId = createMember(ownerCookie, "归属妈妈", "mother");
        Long papaId = createMember(ownerCookie, "归属爸爸", "father");
        String mamaToken = joinMember(mamaId, "own-mama");
        String papaToken = joinMember(papaId, "own-papa");

        // member 创建记录：伪造作者被忽略，强制当前成员
        Long journalId = createJournal(mamaToken, LocalDate.now().toString(), papaId);
        assertThat(readJournal(mamaToken, journalId).get("authorMemberId").asLong()).isEqualTo(mamaId);

        // GET /journals/{id} 同家庭可读；越权 id 返回 404
        assertThat(readJournal(papaToken, journalId).get("id").asLong()).isEqualTo(journalId);
        mvc.perform(get("/api/v1/journals/999999").header("familyos_token", mamaToken))
                .andExpect(status().isNotFound());

        // papa 不能改/删 mama 的记录 → 403
        assertThat(statusOf(put("/api/v1/journals/" + journalId)
                .contentType("application/json").content(journalBody(LocalDate.now().toString(), papaId)),
                papaToken)).isEqualTo(403);
        assertThat(statusOf(delete("/api/v1/journals/" + journalId), papaToken)).isEqualTo(403);

        // mama 可以更新自己的记录；Owner 可以删除任意记录
        mvc.perform(put("/api/v1/journals/" + journalId).header("familyos_token", mamaToken)
                        .contentType("application/json").content(journalBody(LocalDate.now().toString(), mamaId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/v1/journals/" + journalId).cookie(ownerCookie))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/journals/" + journalId).header("familyos_token", mamaToken))
                .andExpect(status().isNotFound());

        // 操作事件与 actor 归因同事务写入
        List<String> journalEvents = jdbc.queryForList(
                "SELECT event_type FROM family_activity_events WHERE entity_type = 'journal' ORDER BY id",
                String.class);
        assertThat(journalEvents).containsExactly("journal.created", "journal.updated", "journal.deleted");
        Long actorAccountId = jdbc.queryForObject(
                "SELECT actor_account_id FROM family_activity_events WHERE event_type = 'journal.created'",
                Long.class);
        assertThat(actorAccountId).isNotNull();
        String actorType = jdbc.queryForObject(
                "SELECT actor_type FROM family_activity_events WHERE event_type = 'journal.deleted'",
                String.class);
        assertThat(actorType).isEqualTo("owner");
    }

    @Test
    void inviteCodeLifecycleAndRateLimit() throws Exception {
        jakarta.servlet.http.Cookie ownerCookie = ownerLogin();
        Long memberId = createMember(ownerCookie, "限流妈妈", "mother");
        String code = createInviteCode(ownerCookie, memberId);

        // 列表只含提示，不含明文
        MvcResult listResult = mvc.perform(get("/api/v1/invite-codes").cookie(ownerCookie))
                .andExpect(status().isOk()).andReturn();
        JsonNode items = JSON.readTree(listResult.getResponse().getContentAsString());
        assertThat(items.size()).isEqualTo(1);
        assertThat(items.get(0).get("codeHint").asText()).doesNotContain(code);
        assertThat(items.get(0).get("status").asText()).isEqualTo("active");

        // 同一邀请码并发核销：两个不同身份，只允许一个成功
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<Integer> first = pool.submit(() -> joinStatusLater(code, "racer-a", start));
        Future<Integer> second = pool.submit(() -> joinStatusLater(code, "racer-b", start));
        start.countDown();
        int successCount = 0;
        if (first.get(60, TimeUnit.SECONDS) == 200) {
            successCount++;
        }
        if (second.get(60, TimeUnit.SECONDS) == 200) {
            successCount++;
        }
        pool.shutdown();
        assertThat(successCount).isEqualTo(1);

        // 失败者换新身份重试：已被其他身份使用 → 统一 INVITE_UNAVAILABLE
        mvc.perform(post("/api/v1/c/auth/join")
                        .contentType("application/json")
                        .content("{\"inviteCode\":\"" + code + "\",\"wechatCode\":\"racer-c\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVITE_UNAVAILABLE"));

        // 失败限流：同 IP 同邀请码 5 次失败后第 6 次 429 + Retry-After
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/c/auth/join")
                            .contentType("application/json")
                            .content("{\"inviteCode\":\"ZZZZ9999\",\"wechatCode\":\"rate-user\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVITE_UNAVAILABLE"));
        }
        mvc.perform(post("/api/v1/c/auth/join")
                        .contentType("application/json")
                        .content("{\"inviteCode\":\"ZZZZ9999\",\"wechatCode\":\"rate-user\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
        clearGuard();

        // 撤销未使用邀请码后不能加入
        String secondCode = createInviteCode(ownerCookie, memberId);
        Long inviteId = jdbc.queryForObject(
                "SELECT id FROM family_invite_codes WHERE used_at IS NULL ORDER BY id DESC LIMIT 1",
                Long.class);
        mvc.perform(delete("/api/v1/invite-codes/" + inviteId).cookie(ownerCookie))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/c/auth/join")
                        .contentType("application/json")
                        .content("{\"inviteCode\":\"" + secondCode + "\",\"wechatCode\":\"late-joiner\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVITE_UNAVAILABLE"));
    }

    @Test
    void taskFeedbackAndMemoryEvents() throws Exception {
        jakarta.servlet.http.Cookie ownerCookie = ownerLogin();
        Long memberId = createMember(ownerCookie, "闭环妈妈", "mother");
        String token = joinMember(memberId, "loop-mama");

        // member 直接创建手动任务 → 允许（白名单 POST /tasks）
        MvcResult createResult = mvc.perform(post("/api/v1/tasks").header("familyos_token", token)
                        .contentType("application/json")
                        .content("{\"title\":\"带娃刷牙\",\"sourceType\":\"manual\",\"dueDate\":\""
                                + LocalDate.now() + "\"}"))
                .andExpect(status().isOk()).andReturn();
        long taskId = JSON.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // 缺反馈分 → 400；带 feedbackScore → 200 且写事件
        mvc.perform(post("/api/v1/tasks/" + taskId + "/complete").header("familyos_token", token)
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/tasks/" + taskId + "/complete").header("familyos_token", token)
                        .contentType("application/json")
                        .content("{\"feedbackScore\":5,\"feedbackNote\":\"很顺利\"}"))
                .andExpect(status().isOk());

        // 记忆候选：Owner 造一条候选，member 拒绝 → 事件
        Long candidateId = seedPendingCandidate();
        mvc.perform(patch("/api/v1/memory-candidates/" + candidateId).header("familyos_token", token)
                        .contentType("application/json").content("{\"status\":\"rejected\"}"))
                .andExpect(status().isOk());

        List<String> eventTypes = jdbc.queryForList(
                "SELECT event_type FROM family_activity_events ORDER BY id", String.class);
        assertThat(eventTypes).contains("task.completed", "memory_candidate.rejected", "identity.bound",
                "invite_code.redeemed");
        Integer feedbackScore = jdbc.queryForObject(
                "SELECT (metadata->>'feedbackScore')::int FROM family_activity_events WHERE event_type = 'task.completed'",
                Integer.class);
        assertThat(feedbackScore).isEqualTo(5);
        // 事件不复制日记正文
        Boolean hasContent = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM family_activity_events WHERE metadata::text LIKE '%带娃%')",
                Boolean.class);
        assertThat(hasContent).isFalse();
    }

    @Test
    void taskTerminalStateProtection() throws Exception {
        jakarta.servlet.http.Cookie ownerCookie = ownerLogin();
        Long memberId = createMember(ownerCookie, "终态妈妈", "mother");
        String token = joinMember(memberId, "terminal-mama");
        MvcResult createResult = mvc.perform(post("/api/v1/tasks").header("familyos_token", token)
                        .contentType("application/json")
                        .content("{\"title\":\"带娃终态任务\",\"sourceType\":\"manual\"}"))
                .andExpect(status().isOk()).andReturn();
        long taskId = JSON.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // 重复 complete：第二次幂等返回 200，且只有一次 task.completed 事件、反馈不被覆盖
        mvc.perform(post("/api/v1/tasks/" + taskId + "/complete").header("familyos_token", token)
                        .contentType("application/json")
                        .content("{\"feedbackScore\":5,\"feedbackNote\":\"第一次\"}"))
                .andExpect(status().isOk());
        MvcResult repeat = mvc.perform(post("/api/v1/tasks/" + taskId + "/complete").header("familyos_token", token)
                        .contentType("application/json")
                        .content("{\"feedbackScore\":1,\"feedbackNote\":\"重试覆盖\"}"))
                .andExpect(status().isOk()).andReturn();
        assertThat(JSON.readTree(repeat.getResponse().getContentAsString()).get("feedbackNote").asText())
                .isEqualTo("第一次");
        Integer completedEvents = jdbc.queryForObject(
                "SELECT COUNT(*) FROM family_activity_events WHERE entity_type = 'task' AND entity_id = '"
                        + taskId + "' AND event_type = 'task.completed'",
                Integer.class);
        assertThat(completedEvents).isEqualTo(1);

        // done → skip 是冲突，不再追加事件
        mvc.perform(post("/api/v1/tasks/" + taskId + "/skip").header("familyos_token", token)
                        .contentType("application/json")
                        .content("{\"feedbackScore\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_TERMINAL_STATE"));

        // skip → complete 同样冲突
        Long skipTaskId = JSON.readTree(mvc.perform(post("/api/v1/tasks").header("familyos_token", token)
                        .contentType("application/json")
                        .content("{\"title\":\"带娃跳过任务\",\"sourceType\":\"manual\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/api/v1/tasks/" + skipTaskId + "/skip").header("familyos_token", token)
                        .contentType("application/json").content("{\"feedbackScore\":2}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/tasks/" + skipTaskId + "/complete").header("familyos_token", token)
                        .contentType("application/json").content("{\"feedbackScore\":4}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_TERMINAL_STATE"));

        // 并发终态：complete 与 skip 同时竞争，恰好一个成功
        Long raceTaskId = JSON.readTree(mvc.perform(post("/api/v1/tasks").header("familyos_token", token)
                        .contentType("application/json")
                        .content("{\"title\":\"带娃并发任务\",\"sourceType\":\"manual\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<Integer> completeSide = pool.submit(() -> finishStatusLater(raceTaskId, "complete", token, start));
        Future<Integer> skipSide = pool.submit(() -> finishStatusLater(raceTaskId, "skip", token, start));
        start.countDown();
        int completeStatus = completeSide.get(60, TimeUnit.SECONDS);
        int skipStatus = skipSide.get(60, TimeUnit.SECONDS);
        pool.shutdown();
        assertThat(completeStatus == 200 ^ skipStatus == 200).isTrue();
        Integer terminalEvents = jdbc.queryForObject(
                "SELECT COUNT(*) FROM family_activity_events WHERE entity_type = 'task' AND entity_id = '"
                        + raceTaskId + "' AND event_type IN ('task.completed', 'task.skipped')",
                Integer.class);
        assertThat(terminalEvents).isEqualTo(1);
    }

    private int finishStatusLater(long taskId, String action, String token, CountDownLatch start) {
        try {
            start.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            MvcResult result = mvc.perform(post("/api/v1/tasks/" + taskId + "/" + action)
                            .header("familyos_token", token)
                            .contentType("application/json").content("{\"feedbackScore\":3}"))
                    .andReturn();
            return result.getResponse().getStatus();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void identityBindingRulesAndDisabledAccountKicked() throws Exception {
        jakarta.servlet.http.Cookie ownerCookie = ownerLogin();
        Long memberId = createMember(ownerCookie, "多身份妈妈", "mother");
        String tokenA = joinMember(memberId, "multi-a");
        Long accountId = jdbc.queryForObject(
                "SELECT id FROM member_accounts WHERE member_id = ?", Long.class, memberId);

        // 同一 provider/App 下第二个身份绑定同一账号 → 409（唯一约束前置校验）
        String secondCode = createInviteCode(ownerCookie, memberId);
        mvc.perform(post("/api/v1/c/auth/join")
                        .contentType("application/json")
                        .content("{\"inviteCode\":\"" + secondCode + "\",\"wechatCode\":\"multi-b\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTITY_ALREADY_BOUND"));

        // 账号模型支持多 provider：真实微信与假微信命名空间隔离，可并存
        jdbc.update("INSERT INTO account_identities (account_id, provider, provider_app_id, provider_subject) "
                + "VALUES (?, 'wechat-miniapp', 'wx-real-app', 'real-openid')", accountId);
        Integer identityCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM account_identities WHERE account_id = ?", Integer.class, accountId);
        assertThat(identityCount).isEqualTo(2);

        // 已绑定身份再绑定其他成员 → 409
        Long otherId = createMember(ownerCookie, "另一位", "father");
        String thirdCode = createInviteCode(ownerCookie, otherId);
        mvc.perform(post("/api/v1/c/auth/join")
                        .contentType("application/json")
                        .content("{\"inviteCode\":\"" + thirdCode + "\",\"wechatCode\":\"multi-a\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTITY_ALREADY_BOUND"));

        // 禁用账号：既有会话立即失效
        jdbc.update("UPDATE member_accounts SET disabled_at = now() WHERE id = ?", accountId);
        mvc.perform(get("/api/v1/c/auth/me").header("familyos_token", tokenA))
                .andExpect(status().isUnauthorized());
    }

    // ---- helpers ----

    private int statusOf(MockHttpServletRequestBuilder builder, String token) throws Exception {
        return mvc.perform(builder.header("familyos_token", token))
                .andReturn().getResponse().getStatus();
    }

    private jakarta.servlet.http.Cookie ownerLogin() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json").content("{\"password\":\"secret\"}"))
                .andExpect(status().isOk()).andReturn();
        jakarta.servlet.http.Cookie cookie = result.getResponse().getCookie("familyos_token");
        assertThat(cookie).isNotNull();
        return cookie;
    }

    private Long createMember(jakarta.servlet.http.Cookie ownerCookie, String name, String role) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/members").cookie(ownerCookie)
                        .contentType("application/json")
                        .content("{\"displayName\":\"" + name + "\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return JSON.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String createInviteCode(jakarta.servlet.http.Cookie ownerCookie, Long memberId) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/invite-codes").cookie(ownerCookie)
                        .contentType("application/json").content("{\"memberId\":" + memberId + "}"))
                .andExpect(status().isOk()).andReturn();
        JsonNode node = JSON.readTree(result.getResponse().getContentAsString());
        assertThat(node.get("code").asText()).hasSize(8);
        return node.get("code").asText();
    }

    private String joinWithCode(String code, String wechatCode) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/c/auth/join")
                        .contentType("application/json")
                        .content("{\"inviteCode\":\"" + code + "\",\"wechatCode\":\"" + wechatCode + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return JSON.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private String joinMember(Long memberId, String wechatCode) throws Exception {
        jakarta.servlet.http.Cookie ownerCookie = ownerLogin();
        String code = createInviteCode(ownerCookie, memberId);
        return joinWithCode(code, wechatCode);
    }

    private int joinStatusLater(String code, String wechatCode, CountDownLatch start) {
        try {
            start.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            MvcResult result = mvc.perform(post("/api/v1/c/auth/join")
                            .contentType("application/json")
                            .content("{\"inviteCode\":\"" + code + "\",\"wechatCode\":\"" + wechatCode + "\"}"))
                    .andReturn();
            return result.getResponse().getStatus();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private Long createJournal(String token, String date, Long forgedAuthorId) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/journals").header("familyos_token", token)
                        .contentType("application/json").content(journalBody(date, forgedAuthorId)))
                .andExpect(status().isOk()).andReturn();
        return JSON.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private static String journalBody(String date, Long authorId) {
        return "{\"journalDate\":\"" + date + "\",\"authorMemberId\":" + authorId
                + ",\"content\":\"记录内容：今天孩子早睡\",\"involvedMemberIds\":[],\"tags\":[],"
                + "\"hasConflict\":false,\"aiAllowed\":true}";
    }

    private JsonNode readJournal(String token, Long id) throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/journals/" + id).header("familyos_token", token))
                .andExpect(status().isOk()).andReturn();
        return JSON.readTree(result.getResponse().getContentAsString());
    }

    private Long seedPendingCandidate() {
        Long summaryId = jdbc.queryForObject(
                "INSERT INTO ai_summaries (family_id, journal_date, summary_json, model_provider, model_name, prompt_version) "
                        + "VALUES (1, CURRENT_DATE, '{}'::jsonb, 'fake', 'fake', 'v2') RETURNING id",
                Long.class);
        return jdbc.queryForObject(
                "INSERT INTO memory_candidates (family_id, source_summary_id, source_type, source_id, journal_date, "
                        + "source_journal_ids, title, content, reason, sensitivity_level, status) "
                        + "VALUES (1, " + summaryId + ", 'ai_summary', " + summaryId
                        + ", CURRENT_DATE, '{}', '候选标题', '候选内容', '理由', 'normal', 'pending') RETURNING id",
                Long.class);
    }
}
