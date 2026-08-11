package com.familyos.ai;

import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.journal.AiSuggestion;
import com.familyos.journal.DailyJournal;
import com.familyos.journal.JournalService;
import com.familyos.journal.SuggestionRepository;
import com.familyos.memory.CandidateRepository;
import com.familyos.memory.MemoryCandidate;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class FamilyCoachService {
    private static final Logger log = LoggerFactory.getLogger(FamilyCoachService.class);
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");
    private static final Set<String> RISK_LEVELS = Set.of("low", "medium", "high");
    private static final String RISK_BOUNDARY = "不诊断，只建议关注或专业求助";
    private static final int SUMMARY_MAX_LENGTH = 2000;
    private static final int LIST_ITEM_MAX_LENGTH = 240;
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int REASON_MAX_LENGTH = 500;
    private static final int SUGGESTED_WORDS_MAX_LENGTH = 500;
    private static final int MEMORY_CONTENT_MAX_LENGTH = 2000;
    private static final int RISK_MESSAGE_MAX_LENGTH = 500;

    private final FamilyRepository families;
    private final MemberRepository members;
    private final JournalService journals;
    private final AiSummaryRepository summaries;
    private final SuggestionRepository suggestions;
    private final CandidateRepository candidates;
    private final ContextAssembler assembler;
    private final PromptLoader promptLoader;
    private final BooleanSupplier cloudAllowed;
    private final boolean providerConfigured;
    private final String modelName;
    private final Function<String, String> modelCaller;
    private final AiModelGateway aiGateway;
    private final AiWriteBoundary aiWrites;
    private final Clock clock;

    @Autowired
    public FamilyCoachService(
            FamilyRepository families,
            MemberRepository members,
            JournalService journals,
            AiSummaryRepository summaries,
            SuggestionRepository suggestions,
            CandidateRepository candidates,
            ContextAssembler assembler,
            PromptLoader promptLoader,
            CloudPermission cloudPermission,
            @Value("${spring.ai.deepseek.chat.options.model:deepseek-chat}") String modelName,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${familyos.ai.provider-configured:}") String apiKey,
            Clock clock,
            ObjectProvider<ChatClient.Builder> chatClientBuilder,
            AiModelGateway aiGateway,
            AiWriteBoundary aiWrites) {
        this(families, members, journals, summaries, suggestions, candidates, assembler, promptLoader,
                cloudPermission::isAllowed, modelName,
                fakeResponseEnabled ? fakeModelCaller() : defaultModelCaller(chatClientBuilder),
                fakeResponseEnabled || (apiKey != null && !apiKey.isBlank()),
                clock,
                aiGateway,
                aiWrites);
    }

    FamilyCoachService(
            FamilyRepository families,
            MemberRepository members,
            JournalService journals,
            AiSummaryRepository summaries,
            SuggestionRepository suggestions,
            CandidateRepository candidates,
            ContextAssembler assembler,
            PromptLoader promptLoader,
            BooleanSupplier cloudAllowed,
            String modelName,
            Function<String, String> modelCaller,
            boolean providerConfigured,
            Clock clock) {
        this(families, members, journals, summaries, suggestions, candidates, assembler, promptLoader,
                cloudAllowed, modelName, modelCaller, providerConfigured, clock, AiModelGateway.direct(),
                AiWriteBoundary.direct());
    }

    private FamilyCoachService(
            FamilyRepository families,
            MemberRepository members,
            JournalService journals,
            AiSummaryRepository summaries,
            SuggestionRepository suggestions,
            CandidateRepository candidates,
            ContextAssembler assembler,
            PromptLoader promptLoader,
            BooleanSupplier cloudAllowed,
            String modelName,
            Function<String, String> modelCaller,
            boolean providerConfigured,
            Clock clock,
            AiModelGateway aiGateway,
            AiWriteBoundary aiWrites) {
        this.families = families;
        this.members = members;
        this.journals = journals;
        this.summaries = summaries;
        this.suggestions = suggestions;
        this.candidates = candidates;
        this.assembler = assembler;
        this.promptLoader = promptLoader;
        this.cloudAllowed = cloudAllowed;
        this.providerConfigured = providerConfigured;
        this.modelName = modelName;
        this.modelCaller = modelCaller;
        this.aiGateway = aiGateway;
        this.aiWrites = aiWrites;
        this.clock = clock;
    }

    public SummaryResult generateSummary(Long familyId, LocalDate date) {
        if (!cloudAllowed.getAsBoolean()) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        Family family = families.findById(familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
        List<Member> memberList = members.findByFamilyId(familyId);
        List<DailyJournal> today = journals.byDate(familyId, date);
        if (today.isEmpty()) {
            throw new BusinessException(ErrorCode.NO_JOURNALS_FOR_DATE, "当天没有记录");
        }
        if (today.stream().noneMatch(DailyJournal::aiAllowed)) {
            throw new BusinessException(ErrorCode.NO_AI_ELIGIBLE_JOURNALS, "今天的记录都不允许 AI 分析");
        }
        if (!providerConfigured) {
            throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                    "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        }

        List<DailyJournal> recent = journals.recent(familyId, date.minusDays(7), date);
        DailySummaryOutput output = callAndParseModel(family, memberList, today, recent);
        return aiWrites.execute(() -> {
            Instant now = Instant.now(clock);
            AiSummary summary = upsertSummary(familyId, date, output, now);
            AiSuggestion suggestion = upsertSuggestionPreservingFeedback(
                    familyId, summary.id(), date.plusDays(1), output.tomorrowAction(), now);
            List<MemoryCandidate> savedCandidates = replacePendingCandidates(
                    familyId, summary.id(), date, today, output, now);
            return new SummaryResult(summary, suggestion, savedCandidates);
        });
    }

    private DailySummaryOutput callAndParseModel(
            Family family,
            List<Member> memberList,
            List<DailyJournal> today,
            List<DailyJournal> recent) {
        BeanOutputConverter<DailySummaryOutput> converter = new BeanOutputConverter<>(DailySummaryOutput.class);
        String context = assembler.assemble(family, memberList, today, recent, promptLoader.version());
        String prompt = promptLoader.dailySummary()
                .replace("{context}", context)
                .replace("{outputSchema}", converter.getFormat());

        String raw;
        try {
            raw = aiGateway.call("daily-summary", prompt, modelCaller);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_CALL_FAILED, "调用模型失败: " + e.getMessage());
        }

        try {
            DailySummaryOutput output = converter.convert(extractJson(raw));
            if (output == null || output.tomorrowAction() == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回缺少明日行动");
            }
            return normalize(output);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析模型输出失败: " + e.getMessage());
        }
    }

    private AiSummary upsertSummary(Long familyId, LocalDate date, DailySummaryOutput output, Instant now) {
        Optional<AiSummary> existing = summaries.findByFamilyIdAndJournalDate(familyId, date);
        return existing
                .map(summary -> summaries.save(new AiSummary(summary.id(), familyId, date, output,
                        "deepseek", modelName, promptLoader.version(), false, summary.createdAt(), now)))
                .orElseGet(() -> summaries.save(new AiSummary(null, familyId, date, output,
                        "deepseek", modelName, promptLoader.version(), false, now, now)));
    }

    private AiSuggestion upsertSuggestionPreservingFeedback(
            Long familyId,
            Long summaryId,
            LocalDate forDate,
            DailySummaryOutput.TomorrowAction action,
            Instant now) {
        List<AiSuggestion> existing = suggestions.findBySourceSummaryId(summaryId);
        Optional<AiSuggestion> editable = existing.stream()
                .filter(suggestion -> "pending".equals(suggestion.status()))
                .filter(suggestion -> suggestion.feedbackScore() == null)
                .filter(suggestion -> suggestion.feedbackNote() == null || suggestion.feedbackNote().isBlank())
                .findFirst();

        return editable
                .map(suggestion -> suggestions.save(new AiSuggestion(suggestion.id(), familyId, summaryId, forDate,
                        action.title(), action.reason(), listOrEmpty(action.steps()), action.suggestedWords(),
                        "pending", null, null, suggestion.createdAt(), now)))
                .orElseGet(() -> suggestions.save(new AiSuggestion(null, familyId, summaryId, forDate,
                        action.title(), action.reason(), listOrEmpty(action.steps()), action.suggestedWords(),
                        "pending", null, null, now, now)));
    }

    private List<MemoryCandidate> replacePendingCandidates(
            Long familyId,
            Long summaryId,
            LocalDate date,
            List<DailyJournal> today,
            DailySummaryOutput output,
            Instant now) {
        candidates.deletePendingBySourceSummaryId(summaryId);
        List<Long> memoryEligibleIds = today.stream()
                .filter(DailyJournal::aiAllowed)
                .filter(DailyJournal::memoryCandidateAllowed)
                .map(DailyJournal::id)
                .toList();
        List<MemoryCandidate> saved = new ArrayList<>();
        for (DailySummaryOutput.MemoryCandidate candidate : listOrEmpty(output.memoryCandidates())) {
            List<Long> sourceIds = listOrEmpty(candidate.sourceJournalIds());
            if (sourceIds.isEmpty() || !memoryEligibleIds.containsAll(sourceIds)) {
                log.warn("Drop memory candidate '{}' because sourceJournalIds are not memory eligible: {}",
                        candidate.title(), sourceIds);
                continue;
            }
            if (isBlank(candidate.title()) || isBlank(candidate.content())) {
                log.warn("Drop memory candidate because title/content is blank");
                continue;
            }
            saved.add(candidates.save(new MemoryCandidate(null, familyId, summaryId, date, sourceIds,
                    candidate.title(), candidate.content(), candidate.reason(), sensitivity(candidate.sensitivity()),
                    "pending", now, now)));
        }
        return saved;
    }

    static DailySummaryOutput normalize(DailySummaryOutput output) {
        String summary = requiredText(output.summary(), "模型返回缺少总结", SUMMARY_MAX_LENGTH);
        DailySummaryOutput.TomorrowAction action = output.tomorrowAction();
        if (action == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回缺少明日行动");
        }
        DailySummaryOutput.TomorrowAction normalizedAction = new DailySummaryOutput.TomorrowAction(
                requiredText(action.title(), "模型返回缺少明日行动标题", TITLE_MAX_LENGTH),
                optionalText(action.reason(), REASON_MAX_LENGTH),
                textList(action.steps(), LIST_ITEM_MAX_LENGTH),
                optionalText(action.suggestedWords(), SUGGESTED_WORDS_MAX_LENGTH));
        return new DailySummaryOutput(
                summary,
                textList(output.positiveSignals(), LIST_ITEM_MAX_LENGTH),
                textList(output.attentionPoints(), LIST_ITEM_MAX_LENGTH),
                normalizedAction,
                memoryCandidates(output.memoryCandidates()),
                riskFlags(output.riskFlags()));
    }

    private static Function<String, String> defaultModelCaller(ObjectProvider<ChatClient.Builder> builderProvider) {
        return prompt -> builderProvider.getObject().build().prompt().user(prompt).call().content();
    }

    static Function<String, String> fakeModelCaller() {
        Pattern journalId = Pattern.compile("journalId\\s+(\\d+)");
        return prompt -> {
            String eligibleSection = prompt;
            int memorySectionStart = prompt.indexOf("# memoryEligibleJournals");
            if (memorySectionStart >= 0) {
                int nextSectionStart = prompt.indexOf("\n# ", memorySectionStart + 1);
                eligibleSection = nextSectionStart > memorySectionStart
                        ? prompt.substring(memorySectionStart, nextSectionStart)
                        : prompt.substring(memorySectionStart);
            }
            var matcher = journalId.matcher(eligibleSection);
            String sourceId = matcher.find() ? matcher.group(1) : "1";
            return """
                    {
                      "summary": "今天的家庭记录已经整理完成，整体状态平稳。",
                      "positiveSignals": ["有一条值得被看见的家庭互动"],
                      "attentionPoints": ["明天继续保持一个轻量、具体的回应"],
                      "tomorrowAction": {
                        "title": "用一句具体的话回应家人",
                        "reason": "具体回应比泛泛鼓励更容易被感受到。",
                        "steps": ["找一个自然时刻", "说出你观察到的具体行为", "补上一句感谢或肯定"],
                        "suggestedWords": "我看到你刚才做的那件事了，谢谢你。"
                      },
                      "memoryCandidates": [
                        {
                          "title": "一个值得保存的家庭瞬间",
                          "content": "今天的记录里出现了一个值得以后回看的家庭瞬间。",
                          "reason": "这类小事能帮助家庭记住彼此如何相处。",
                          "sensitivity": "normal",
                          "sourceJournalIds": [%s]
                        }
                      ],
                      "riskFlags": []
                    }
                    """.formatted(sourceId);
        };
    }

    private static String extractJson(String raw) {
        if (raw == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型没有返回内容");
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                trimmed = trimmed.substring(firstNewline + 1, lastFence).trim();
            }
        }
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return trimmed;
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        return trimmed;
    }

    private static String sensitivity(String value) {
        return SENSITIVITIES.contains(value) ? value : "normal";
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static <T> List<T> listOrEmpty(List<T> value) {
        return value == null ? List.of() : value;
    }

    private static String requiredText(String value, String message, int maxLength) {
        String normalized = optionalText(value, maxLength);
        if (normalized == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, message);
        }
        return normalized;
    }

    private static String optionalText(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            return null;
        }
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private static List<String> textList(List<String> value, int maxLength) {
        return listOrEmpty(value).stream()
                .map(text -> optionalText(text, maxLength))
                .filter(text -> text != null)
                .toList();
    }

    private static List<Long> sourceIds(List<Long> value) {
        return listOrEmpty(value).stream()
                .filter(id -> id != null)
                .distinct()
                .toList();
    }

    private static List<DailySummaryOutput.MemoryCandidate> memoryCandidates(
            List<DailySummaryOutput.MemoryCandidate> value) {
        return listOrEmpty(value).stream()
                .filter(candidate -> candidate != null)
                .map(candidate -> new DailySummaryOutput.MemoryCandidate(
                        optionalText(candidate.title(), TITLE_MAX_LENGTH),
                        optionalText(candidate.content(), MEMORY_CONTENT_MAX_LENGTH),
                        optionalText(candidate.reason(), REASON_MAX_LENGTH),
                        sensitivity(optionalText(candidate.sensitivity(), LIST_ITEM_MAX_LENGTH)),
                        sourceIds(candidate.sourceJournalIds())))
                .filter(candidate -> candidate.title() != null && candidate.content() != null)
                .toList();
    }

    private static List<DailySummaryOutput.RiskFlag> riskFlags(List<DailySummaryOutput.RiskFlag> value) {
        return listOrEmpty(value).stream()
                .filter(flag -> flag != null)
                .map(flag -> new DailySummaryOutput.RiskFlag(
                        riskLevel(flag.level()),
                        optionalText(flag.message(), RISK_MESSAGE_MAX_LENGTH),
                        RISK_BOUNDARY))
                .filter(flag -> flag.message() != null)
                .toList();
    }

    private static String riskLevel(String value) {
        String normalized = optionalText(value, LIST_ITEM_MAX_LENGTH);
        return RISK_LEVELS.contains(normalized) ? normalized : "medium";
    }

}
