package com.familyos.auth.consumer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * AUTH-09/AUTH-10：member 白名单按方法与精确路径匹配；{id} 只匹配数字段；
 * 未知路径默认拒绝；GET /tasks 与 /memory-candidates 有查询参数约束。
 */
class MemberAccessInterceptorTest {

    private final MemberAccessInterceptor interceptor = new MemberAccessInterceptor();

    @Test
    void whitelistedRulesPass() {
        assertThat(allows("GET", "/api/v1/c/auth/me")).isTrue();
        assertThat(allows("POST", "/api/v1/c/auth/logout")).isTrue();
        assertThat(allows("GET", "/api/v1/c/ai-status")).isTrue();
        assertThat(allows("GET", "/api/v1/members")).isTrue();
        assertThat(allows("GET", "/api/v1/journals")).isTrue();
        assertThat(allows("POST", "/api/v1/journals")).isTrue();
        assertThat(allows("GET", "/api/v1/journals/recent-days")).isTrue();
        assertThat(allows("GET", "/api/v1/journals/42")).isTrue();
        assertThat(allows("PUT", "/api/v1/journals/42")).isTrue();
        assertThat(allows("DELETE", "/api/v1/journals/42")).isTrue();
        assertThat(allows("GET", "/api/v1/summaries")).isTrue();
        assertThat(allows("POST", "/api/v1/summaries")).isTrue();
        assertThat(allows("GET", "/api/v1/suggestions")).isTrue();
        assertThat(allows("POST", "/api/v1/task-drafts/from-suggestion/9")).isTrue();
        assertThat(allows("POST", "/api/v1/tasks")).isTrue();
        assertThat(allows("POST", "/api/v1/tasks/7/complete")).isTrue();
        assertThat(allows("POST", "/api/v1/tasks/7/skip")).isTrue();
        assertThat(allows("PATCH", "/api/v1/memory-candidates/3")).isTrue();
        assertThat(allows("POST", "/api/v1/memory-candidates/3/confirm")).isTrue();
    }

    @Test
    void unknownPathsAreDeniedByDefault() {
        assertThat(allows("GET", "/api/v1/invite-codes")).isFalse();
        assertThat(allows("POST", "/api/v1/invite-codes")).isFalse();
        assertThat(allows("DELETE", "/api/v1/invite-codes/1")).isFalse();
        assertThat(allows("GET", "/api/v1/export/full")).isFalse();
        assertThat(allows("GET", "/api/v1/export/monthly")).isFalse();
        assertThat(allows("GET", "/api/v1/ai/settings")).isFalse();
        assertThat(allows("PUT", "/api/v1/ai/settings/cloud-permission")).isFalse();
        assertThat(allows("GET", "/api/v1/families/me")).isFalse();
        assertThat(allows("PUT", "/api/v1/families/me")).isFalse();
        assertThat(allows("POST", "/api/v1/members")).isFalse();
        assertThat(allows("PUT", "/api/v1/members/2")).isFalse();
        assertThat(allows("DELETE", "/api/v1/members/2")).isFalse();
        assertThat(allows("GET", "/api/v1/timeline")).isFalse();
        assertThat(allows("GET", "/api/v1/tasks/1")).isFalse();
        assertThat(allows("PATCH", "/api/v1/tasks/1")).isFalse();
        assertThat(allows("POST", "/api/v1/tasks/1/archive")).isFalse();
        assertThat(allows("GET", "/api/v1/memories/recent")).isFalse();
        assertThat(allows("DELETE", "/api/v1/summaries")).isFalse();
        assertThat(allows("POST", "/api/v1/task-drafts")).isFalse();
        assertThat(allows("POST", "/api/v1/auth/login")).isFalse();
        assertThat(allows("GET", "/api/v1/future-feature")).isFalse();
    }

    @Test
    void queryConstraintsAreEnforced() {
        assertThat(allows("GET", "/api/v1/tasks", params("scope", "today"))).isTrue();
        assertThat(allows("GET", "/api/v1/tasks", params("scope", "overdue"))).isTrue();
        assertThat(allows("GET", "/api/v1/tasks", Map.of())).isFalse();
        assertThat(allows("GET", "/api/v1/tasks", params("status", "pending"))).isFalse();
        assertThat(allows("GET", "/api/v1/tasks", params("scope", "completed"))).isFalse();
        assertThat(allows("GET", "/api/v1/memory-candidates", params("status", "pending"))).isTrue();
        assertThat(allows("GET", "/api/v1/memory-candidates", params("status", "confirmed"))).isFalse();
    }

    @Test
    void pathVariablesOnlyMatchDigits() {
        assertThat(allows("PUT", "/api/v1/journals/recent-days")).isFalse();
        assertThat(allows("DELETE", "/api/v1/journals/recent-days")).isFalse();
        assertThat(allows("POST", "/api/v1/tasks/abc/complete")).isFalse();
        assertThat(allows("POST", "/api/v1/journals/1/extra")).isFalse();
        assertThat(allows("GET", "/api/v1/journals/42/segments")).isFalse();
    }

    private boolean allows(String method, String path) {
        return interceptor.isAllowed(method, path, name -> null);
    }

    private boolean allows(String method, String path, Map<String, String> query) {
        return interceptor.isAllowed(method, path, query::get);
    }

    private static Map<String, String> params(String key, String value) {
        Map<String, String> map = new HashMap<>();
        map.put(key, value);
        return map;
    }
}
