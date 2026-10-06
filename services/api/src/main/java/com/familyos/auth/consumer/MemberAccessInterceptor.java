package com.familyos.auth.consumer;

import cn.dev33.satoken.stp.StpUtil;
import com.familyos.auth.oidc.OidcController;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * member 默认拒绝 + 精确白名单（AUTH-09/AUTH-10）。Owner 会话不受限；
 * 白名单按“HTTP 方法 + 路径模式”配置，{id} 只匹配数字段；未知或未来
 * 新增接口对 member 一律 403。异常经 DispatcherServlet 交给
 * GlobalExceptionHandler，保持 403 语义不被 Sa-Token 过滤器改写为 401。
 */
@Component
@ConditionalOnProperty(prefix = "familyos.c-end", name = "enabled", havingValue = "true")
public class MemberAccessInterceptor implements HandlerInterceptor {

    /** GET /tasks 仅允许 scope=today|overdue（今日/逾期两次独立请求）。 */
    private static final Set<String> TASK_SCOPES = Set.of("today", "overdue");

    /** GET /memory-candidates 仅允许 status=pending。 */
    private static final Set<String> CANDIDATE_STATUSES = Set.of("pending");

    private static final UnaryOperator<String> NO_PARAMS = name -> null;

    private record Rule(String method, Pattern path, QueryConstraint constraint) {}

    private interface QueryConstraint {
        boolean allows(UnaryOperator<String> parameter);
    }

    private static final List<Rule> RULES = buildRules();

    static List<Rule> buildRules() {
        return List.of(
                rule("GET", "/api/v1/c/auth/me"),
                rule("POST", "/api/v1/c/auth/logout"),
                rule("GET", "/api/v1/c/ai-status"),
                rule("GET", "/api/v1/members"),
                rule("GET", "/api/v1/journals"),
                rule("POST", "/api/v1/journals"),
                rule("GET", "/api/v1/journals/recent-days"),
                rule("GET", "/api/v1/journals/{id}"),
                rule("PUT", "/api/v1/journals/{id}"),
                rule("DELETE", "/api/v1/journals/{id}"),
                rule("GET", "/api/v1/summaries"),
                rule("POST", "/api/v1/summaries"),
                rule("GET", "/api/v1/suggestions"),
                rule("POST", "/api/v1/task-drafts/from-suggestion/{id}"),
                rule("POST", "/api/v1/tasks"),
                rule("POST", "/api/v1/tasks/{id}/complete"),
                rule("POST", "/api/v1/tasks/{id}/skip"),
                new Rule("GET", compile("/api/v1/tasks"),
                        parameter -> containsNonNull(TASK_SCOPES, parameter.apply("scope"))),
                new Rule("GET", compile("/api/v1/memory-candidates"),
                        parameter -> containsNonNull(CANDIDATE_STATUSES, parameter.apply("status"))),
                rule("PATCH", "/api/v1/memory-candidates/{id}"),
                rule("POST", "/api/v1/memory-candidates/{id}/confirm"));
    }

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull Object handler) {
        if (OidcController.isPublicRequest(request.getMethod(), request.getRequestURI())) {
            return true;
        }
        if (!StpUtil.isLogin()) {
            return true; // Sa-Token 过滤器已保证登录；此处不重复处理。
        }
        String loginId = StpUtil.getLoginIdAsString();
        if (!loginId.startsWith(CurrentSubjectResolver.MEMBER_LOGIN_PREFIX)) {
            return true; // Owner 会话保持既有全部访问。
        }
        UnaryOperator<String> parameter = name -> request.getParameter(name);
        if (!isAllowed(request.getMethod(), request.getRequestURI(), parameter)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "家庭成员无权访问该功能");
        }
        return true;
    }

    boolean isAllowed(String method, String path, UnaryOperator<String> parameterLookup) {
        return RULES.stream()
                .anyMatch(rule -> rule.method().equals(method)
                        && rule.path().matcher(path).matches()
                        && rule.constraint().allows(parameterLookup == null ? NO_PARAMS : parameterLookup));
    }

    private static Rule rule(String method, String pattern) {
        return new Rule(method, compile(pattern), parameter -> true);
    }

    private static boolean containsNonNull(Set<String> values, String value) {
        return value != null && values.contains(value);
    }

    /** {id} 等路径变量只匹配纯数字段，避免误匹配 recent-days 等字面量。 */
    private static Pattern compile(String pattern) {
        StringBuilder regex = new StringBuilder("^");
        for (String segment : pattern.split("/")) {
            if (segment.isEmpty()) {
                continue;
            }
            regex.append('/');
            if (segment.startsWith("{") && segment.endsWith("}")) {
                regex.append("\\d+");
            } else {
                regex.append(Pattern.quote(segment));
            }
        }
        regex.append('$');
        return Pattern.compile(regex.toString());
    }
}
