package com.familyos.report;

import com.familyos.ai.AiModelGateway;
import com.familyos.ai.AiWriteBoundary;
import com.familyos.ai.CloudPermission;
import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Family weekly report. Local statistics are always computed; the AI
 * narrative is only attempted when the runtime cloud permission allows it and
 * a provider is configured. Reports persist per (family, week_start) and
 * regenerating the same week overwrites, matching ai_summaries semantics.
 */
@Service
public class WeeklyReportService {

    private static final Logger log = LoggerFactory.getLogger(WeeklyReportService.class);

    private static final int HISTORY_LIMIT = 12;
    private static final int SUMMARY_MAX_LENGTH = 1200;
    private static final int LIST_ITEM_MAX_LENGTH = 300;

    private final FamilyRepository families;
    private final JdbcTemplate jdbc;
    private final WeeklyReportRepository reports;
    private final CloudPermission cloudPermission;
    private final PromptLoader promptLoader;
    private final boolean providerConfigured;
    private final String modelName;
    private final Function<String, String> modelCaller;
    private final AiModelGateway aiGateway;
    private final AiWriteBoundary aiWrites;
    private final Clock clock;

    @Autowired
    public WeeklyReportService(
            FamilyRepository families,
            JdbcTemplate jdbc,
            WeeklyReportRepository reports,
            CloudPermission cloudPermission,
            PromptLoader promptLoader,
            @Value("${spring.ai.deepseek.chat.options.model:deepseek-chat}") String modelName,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${familyos.ai.provider-configured:}") String apiKey,
            Clock clock,
            ObjectProvider<ChatClient.Builder> chatClientBuilder,
            AiModelGateway aiGateway,
            AiWriteBoundary aiWrites) {
        this(families, jdbc, reports, cloudPermission, promptLoader,
                fakeResponseEnabled || (apiKey != null && !apiKey.isBlank()),
                modelName,
                fakeResponseEnabled ? fakeModelCaller() : defaultModelCaller(chatClientBuilder),
                clock,
                aiGateway,
                aiWrites);
    }

    WeeklyReportService(
            FamilyRepository families,
            JdbcTemplate jdbc,
            WeeklyReportRepository reports,
            CloudPermission cloudPermission,
            PromptLoader promptLoader,
            boolean providerConfigured,
            String modelName,
            Function<String, String> modelCaller,
            Clock clock) {
        this(families, jdbc, reports, cloudPermission, promptLoader, providerConfigured, modelName, modelCaller,
                clock, AiModelGateway.direct(), AiWriteBoundary.direct());
    }

    private WeeklyReportService(
            FamilyRepository families,
            JdbcTemplate jdbc,
            WeeklyReportRepository reports,
            CloudPermission cloudPermission,
            PromptLoader promptLoader,
            boolean providerConfigured,
            String modelName,
            Function<String, String> modelCaller,
            Clock clock,
            AiModelGateway aiGateway,
            AiWriteBoundary aiWrites) {
        this.families = families;
        this.jdbc = jdbc;
        this.reports = reports;
        this.cloudPermission = cloudPermission;
        this.promptLoader = promptLoader;
        this.providerConfigured = providerConfigured;
        this.modelName = modelName;
        this.modelCaller = modelCaller;
        this.aiGateway = aiGateway;
        this.aiWrites = aiWrites;
        this.clock = clock;
    }

    public WeeklyReport get(Long familyId, LocalDate weekStart) {
        return reports.findByFamilyIdAndWeekStart(familyId, weekStart).orElse(null);
    }

    public List<WeeklyReport> history(Long familyId) {
        return reports.findHistory(familyId, HISTORY_LIMIT);
    }

    public WeeklyReport generate(Long familyId, LocalDate requestedWeekStart) {
        Family family = families.findById(familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
        LocalDate weekStart = requestedWeekStart == null
                ? currentWeekStart(family)
                : requestedWeekStart;
        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "weekStart 必须是周一");
        }
        if (weekStart.isAfter(currentWeekStart(family))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "不能生成未来周的周报");
        }

        WeeklyReportStats stats = computeStats(familyId, weekStart);
        NarrativeOutcome outcome = maybeGenerateNarrative(familyId, weekStart, stats);

        return aiWrites.execute(() -> {
            Instant now = Instant.now(clock);
            return reports.findByFamilyIdAndWeekStart(familyId, weekStart)
                    .map(existing -> reports.save(new WeeklyReport(existing.id(), familyId, weekStart, stats,
                            outcome.narrative(), outcome.modelProvider(), outcome.modelName(), outcome.promptVersion(),
                            existing.createdAt(), now)))
                    .orElseGet(() -> reports.save(new WeeklyReport(null, familyId, weekStart, stats,
                            outcome.narrative(), outcome.modelProvider(), outcome.modelName(), outcome.promptVersion(),
                            now, now)));
        });
    }

    private record NarrativeOutcome(
            WeeklyReportNarrative narrative, String modelProvider, String modelName, String promptVersion) {}

    private NarrativeOutcome maybeGenerateNarrative(Long familyId, LocalDate weekStart, WeeklyReportStats stats) {
        if (!cloudPermission.isAllowed() || !providerConfigured) {
            return new NarrativeOutcome(null, null, null, null);
        }
        try {
            WeeklyReportNarrative narrative = callAndParseNarrative(familyId, weekStart, stats);
            return new NarrativeOutcome(narrative, "deepseek", modelName, "v1");
        } catch (Exception e) {
            // Stats-only fallback: a narrative failure must not lose the report.
            log.warn("Weekly report narrative generation failed for week {}: {}", weekStart, e.getMessage());
            return new NarrativeOutcome(null, null, null, null);
        }
    }

    public void delete(Long familyId, LocalDate weekStart) {
        reports.findByFamilyIdAndWeekStart(familyId, weekStart)
                .ifPresent(report -> reports.deleteById(report.id()));
    }

    public LocalDate currentWeekStart(Family family) {
        LocalDate today = Instant.now(clock)
                .atZone(ZoneId.of(family.timezone()))
                .toLocalDate();
        return today.with(DayOfWeek.MONDAY);
    }

    private WeeklyReportStats computeStats(Long familyId, LocalDate weekStart) {
        LocalDate weekEnd = weekStart.plusDays(7);
        int[] journalCounts = jdbc.query(
                """
                SELECT count(DISTINCT journal_date) AS days, count(*) AS entries
                FROM daily_journals
                WHERE family_id = ? AND journal_date >= ? AND journal_date < ?
                """,
                rs -> rs.next() ? new int[] {rs.getInt("days"), rs.getInt("entries")} : new int[] {0, 0},
                familyId, weekStart, weekEnd);
        int[] taskCounts = jdbc.query(
                """
                SELECT
                  count(*) FILTER (WHERE status = 'done') AS done,
                  count(*) FILTER (WHERE status = 'skipped') AS skipped
                FROM family_tasks
                WHERE family_id = ? AND status IN ('done', 'skipped')
                  AND updated_at >= ?::date AND updated_at < ?::date
                """,
                rs -> rs.next() ? new int[] {rs.getInt("done"), rs.getInt("skipped")} : new int[] {0, 0},
                familyId, weekStart, weekEnd);
        Integer memories = jdbc.queryForObject(
                """
                SELECT count(*) FROM family_memories
                WHERE family_id = ? AND created_at >= ?::date AND created_at < ?::date
                """,
                Integer.class, familyId, weekStart, weekEnd);
        Integer ruleReviews = jdbc.queryForObject(
                """
                SELECT count(*) FROM child_rule_reviews
                WHERE family_id = ? AND review_date >= ? AND review_date < ?
                """,
                Integer.class, familyId, weekStart, weekEnd);
        return new WeeklyReportStats(
                journalCounts[0],
                journalCounts[1],
                taskCounts[0],
                taskCounts[1],
                memories == null ? 0 : memories,
                ruleReviews == null ? 0 : ruleReviews);
    }

    private WeeklyReportNarrative callAndParseNarrative(
            Long familyId, LocalDate weekStart, WeeklyReportStats stats) {
        BeanOutputConverter<WeeklyReportNarrative> converter = new BeanOutputConverter<>(WeeklyReportNarrative.class);
        String prompt = promptLoader.weeklyFamilyReport()
                .replace("{context}", narrativeContext(familyId, weekStart, stats))
                .replace("{outputSchema}", converter.getFormat());

        String raw;
        try {
            raw = aiGateway.call("weekly-report", prompt, modelCaller);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_CALL_FAILED, "调用模型失败: " + e.getMessage());
        }
        try {
            WeeklyReportNarrative narrative = converter.convert(extractJson(raw));
            if (narrative == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回为空");
            }
            return normalize(narrative);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析模型输出失败: " + e.getMessage());
        }
    }

    /**
     * Narrative context: stats plus this week's AI-permitted journal contents.
     * Journals with ai_allowed=false never enter the prompt.
     */
    private String narrativeContext(Long familyId, LocalDate weekStart, WeeklyReportStats stats) {
        StringBuilder context = new StringBuilder();
        context.append("# 本周统计\n");
        context.append("记录天数: ").append(stats.journalDays()).append('\n');
        context.append("记录条数: ").append(stats.journalEntries()).append('\n');
        context.append("完成任务: ").append(stats.tasksCompleted()).append('\n');
        context.append("跳过任务: ").append(stats.tasksSkipped()).append('\n');
        context.append("新增家庭记忆: ").append(stats.memoriesConfirmed()).append('\n');
        context.append("儿童规则复盘: ").append(stats.childRuleReviews()).append('\n');
        context.append("\n# 本周允许 AI 分析的原始记录\n");
        List<String> entries = jdbc.query(
                """
                SELECT journal_date::text || ' ' || content AS line
                FROM daily_journals
                WHERE family_id = ? AND journal_date >= ? AND journal_date < ? + 7 AND ai_allowed
                ORDER BY journal_date, created_at
                LIMIT 100
                """,
                (rs, rowNum) -> rs.getString("line"),
                familyId, weekStart, weekStart);
        if (entries.isEmpty()) {
            context.append("（本周没有允许 AI 分析的记录）\n");
        } else {
            entries.forEach(line -> context.append("- ").append(line).append('\n'));
        }
        return context.toString();
    }

    static WeeklyReportNarrative normalize(WeeklyReportNarrative narrative) {
        if (narrative.summary() == null || narrative.summary().isBlank()) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回缺少周总结");
        }
        return new WeeklyReportNarrative(
                clamp(narrative.summary().trim(), SUMMARY_MAX_LENGTH),
                textList(narrative.highlights()),
                textList(narrative.attentionPoints()),
                textList(narrative.nextWeekSuggestions()));
    }

    private static List<String> textList(List<String> items) {
        if (items == null) {
            return List.of();
        }
        return items.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(item -> clamp(item.trim(), LIST_ITEM_MAX_LENGTH))
                .toList();
    }

    private static String clamp(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }

    private static String extractJson(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        return start >= 0 && end > start ? trimmed.substring(start, end + 1) : trimmed;
    }

    private static Function<String, String> defaultModelCaller(ObjectProvider<ChatClient.Builder> builderProvider) {
        return prompt -> builderProvider.getObject().build().prompt().user(prompt).call().content();
    }

    static Function<String, String> fakeModelCaller() {
        return prompt -> """
                {
                  "summary": "这是 Fake AI 生成的本周家庭周报总结。",
                  "highlights": ["本周保持了稳定的记录节奏"],
                  "attentionPoints": [" Fake AI 提示：注意真实模型下这里会给出关注点"],
                  "nextWeekSuggestions": ["继续每天记录一件小事"]
                }
                """;
    }
}
