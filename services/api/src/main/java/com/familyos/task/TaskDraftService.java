package com.familyos.task;

import com.familyos.ai.CloudPermission;
import com.familyos.ai.AiModelGateway;
import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.journal.AiSuggestion;
import com.familyos.journal.DailyJournal;
import com.familyos.journal.JournalService;
import com.familyos.journal.SuggestionRepository;
import com.familyos.memory.MemoryRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class TaskDraftService {
    private static final int INPUT_MAX_LENGTH = 1000;
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int DESCRIPTION_MAX_LENGTH = 2000;
    private static final int CONTEXT_ITEM_MAX_LENGTH = 300;
    private static final int CLARIFICATION_MAX_LENGTH = 240;
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");

    private final FamilyRepository families;
    private final MemberRepository members;
    private final JournalService journals;
    private final MemoryRepository memories;
    private final SuggestionRepository suggestions;
    private final TaskRepository tasks;
    private final PromptLoader promptLoader;
    private final BooleanSupplier cloudAllowed;
    private final boolean fakeResponseEnabled;
    private final boolean providerConfigured;
    private final Function<String, String> modelCaller;
    private final AiModelGateway aiGateway;
    private final Clock clock;

    @Autowired
    public TaskDraftService(
            FamilyRepository families,
            MemberRepository members,
            JournalService journals,
            MemoryRepository memories,
            SuggestionRepository suggestions,
            TaskRepository tasks,
            PromptLoader promptLoader,
            CloudPermission cloudPermission,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${familyos.ai.provider-configured:}") String apiKey,
            Clock clock,
            ObjectProvider<ChatClient.Builder> chatClientBuilder,
            AiModelGateway aiGateway) {
        this(families, members, journals, memories, suggestions, tasks, promptLoader,
                cloudPermission::isAllowed,
                fakeResponseEnabled,
                fakeResponseEnabled || (apiKey != null && !apiKey.isBlank()),
                defaultModelCaller(chatClientBuilder),
                clock,
                aiGateway);
    }

    TaskDraftService(
            FamilyRepository families,
            MemberRepository members,
            JournalService journals,
            MemoryRepository memories,
            SuggestionRepository suggestions,
            TaskRepository tasks,
            PromptLoader promptLoader,
            BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            Clock clock) {
        this(families, members, journals, memories, suggestions, tasks, promptLoader, cloudAllowed,
                fakeResponseEnabled, providerConfigured, modelCaller, clock, AiModelGateway.direct());
    }

    private TaskDraftService(
            FamilyRepository families,
            MemberRepository members,
            JournalService journals,
            MemoryRepository memories,
            SuggestionRepository suggestions,
            TaskRepository tasks,
            PromptLoader promptLoader,
            BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            Clock clock,
            AiModelGateway aiGateway) {
        this.families = families;
        this.members = members;
        this.journals = journals;
        this.memories = memories;
        this.suggestions = suggestions;
        this.tasks = tasks;
        this.promptLoader = promptLoader;
        this.cloudAllowed = cloudAllowed;
        this.fakeResponseEnabled = fakeResponseEnabled;
        this.providerConfigured = providerConfigured;
        this.modelCaller = modelCaller;
        this.aiGateway = aiGateway;
        this.clock = clock;
    }

    public TaskDraft fromSuggestion(Long familyId, Long suggestionId) {
        Family family = requireFamily(familyId);
        AiSuggestion suggestion = suggestions.findById(suggestionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "来源建议不存在"));
        if (!familyId.equals(suggestion.familyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "来源建议不存在");
        }
        tasks.findByFamilyIdAndSource(familyId, "ai_suggestion", suggestionId)
                .ifPresent(task -> {
                    throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这条建议已转为任务");
                });
        return new TaskDraft(
                requiredText(suggestion.title(), "建议标题不能为空", TITLE_MAX_LENGTH),
                suggestionDescription(suggestion),
                familyToday(family),
                null,
                null,
                "normal",
                "ai_suggestion",
                suggestionId,
                1.0,
                null);
    }

    public TaskDraft fromInbox(Long familyId, TaskDraftRequest req) {
        Family family = requireFamily(familyId);
        String input = requiredText(req == null ? null : req.input(), "请输入要交代的家庭事务", INPUT_MAX_LENGTH);
        LocalDate today = familyToday(family);
        if (!cloudAllowed.getAsBoolean()) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        if (fakeResponseEnabled) {
            return new TaskDraft(input, null, today, null, null, "normal", "ai_inbox", null, 0.6, null);
        }
        if (!providerConfigured) {
            throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                    "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        }

        List<Member> memberList = members.findByFamilyId(familyId);
        String prompt = buildPrompt(family, memberList, input, today);
        String raw;
        try {
            raw = aiGateway.call("task-draft", prompt, modelCaller);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_CALL_FAILED, "调用模型失败: " + e.getMessage());
        }

        try {
            BeanOutputConverter<TaskDraftOutput> converter = new BeanOutputConverter<>(TaskDraftOutput.class);
            TaskDraftOutput output = converter.convert(extractJson(raw));
            if (output == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回任务草稿为空");
            }
            return normalizeOutput(output, today, memberList);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析任务草稿失败: " + e.getMessage());
        }
    }

    private TaskDraft normalizeOutput(TaskDraftOutput output, LocalDate today, List<Member> memberList) {
        return new TaskDraft(
                requiredModelText(output.title(), "模型返回缺少任务标题", TITLE_MAX_LENGTH),
                optionalText(output.description(), DESCRIPTION_MAX_LENGTH),
                output.dueDate() == null ? today : output.dueDate(),
                output.dueTime(),
                normalizeAssignedMember(output.assignedMemberId(), memberList),
                normalizeSensitivity(output.sensitivityLevel()),
                "ai_inbox",
                null,
                normalizeConfidence(output.confidence()),
                optionalText(output.clarificationQuestion(), CLARIFICATION_MAX_LENGTH));
    }

    private String buildPrompt(Family family, List<Member> memberList, String input, LocalDate today) {
        BeanOutputConverter<TaskDraftOutput> converter = new BeanOutputConverter<>(TaskDraftOutput.class);
        String context = taskContext(family, memberList, input, today);
        return promptLoader.taskDraft()
                .replace("{context}", context)
                .replace("{outputSchema}", converter.getFormat());
    }

    private String taskContext(Family family, List<Member> memberList, String input, LocalDate today) {
        StringBuilder sb = new StringBuilder();
        sb.append("# family\n");
        sb.append("name: ").append(family.name()).append("\n");
        sb.append("timezone: ").append(family.timezone()).append("\n");
        sb.append("localDate: ").append(today).append("\n\n");
        sb.append("# members\n");
        for (Member member : memberList) {
            sb.append("- id ").append(member.id())
                    .append(" name ").append(member.displayName())
                    .append(" role ").append(member.role());
            if (member.notes() != null && !member.notes().isBlank()) {
                sb.append(" notes ").append(limit(member.notes(), CONTEXT_ITEM_MAX_LENGTH));
            }
            sb.append("\n");
        }
        sb.append("\n# userInput\n").append(input).append("\n");
        sb.append("\n# recentJournals\n");
        journals.recent(family.id(), today.minusDays(7), today.plusDays(1)).stream()
                .filter(DailyJournal::aiAllowed)
                .limit(12)
                .forEach(journal -> sb.append("- ")
                        .append(journal.journalDate())
                        .append(" tags ").append(journal.tags())
                        .append(" mood ").append(journal.mood())
                        .append(" content ").append(limit(journal.content(), CONTEXT_ITEM_MAX_LENGTH))
                        .append("\n"));
        sb.append("\n# memories\n");
        memories.findByFamilyIdOrderByOccurredDateDesc(family.id()).stream()
                .limit(12)
                .forEach(memory -> sb.append("- ")
                        .append(memory.occurredDate())
                        .append(" ")
                        .append(limit(memory.title(), CONTEXT_ITEM_MAX_LENGTH))
                        .append(": ")
                        .append(limit(memory.content(), CONTEXT_ITEM_MAX_LENGTH))
                        .append("\n"));
        return sb.toString();
    }

    private Family requireFamily(Long familyId) {
        return families.findById(familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
    }

    private LocalDate familyToday(Family family) {
        try {
            return LocalDate.now(clock.withZone(ZoneId.of(family.timezone())));
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }

    private Long normalizeAssignedMember(Long assignedMemberId, List<Member> memberList) {
        if (assignedMemberId == null) {
            return null;
        }
        return memberList.stream().map(Member::id).anyMatch(assignedMemberId::equals)
                ? assignedMemberId
                : null;
    }

    private static String suggestionDescription(AiSuggestion suggestion) {
        StringBuilder sb = new StringBuilder();
        if (suggestion.reason() != null && !suggestion.reason().isBlank()) {
            sb.append("理由：").append(suggestion.reason().trim());
        }
        if (suggestion.steps() != null && !suggestion.steps().isEmpty()) {
            if (!sb.isEmpty()) {
                sb.append("\n\n");
            }
            sb.append("步骤：");
            int index = 1;
            for (String step : suggestion.steps()) {
                if (step != null && !step.isBlank()) {
                    sb.append("\n").append(index++).append(". ").append(step.trim());
                }
            }
        }
        if (suggestion.suggestedWords() != null && !suggestion.suggestedWords().isBlank()) {
            if (!sb.isEmpty()) {
                sb.append("\n\n");
            }
            sb.append("建议话术：").append(suggestion.suggestedWords().trim());
        }
        return optionalText(sb.toString(), DESCRIPTION_MAX_LENGTH);
    }

    private static String normalizeSensitivity(String value) {
        String normalized = optionalText(value, CONTEXT_ITEM_MAX_LENGTH);
        return SENSITIVITIES.contains(normalized) ? normalized : "normal";
    }

    private static double normalizeConfidence(Double value) {
        if (value == null) {
            return 0.7;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static String requiredText(String value, String message, int maxLength) {
        String normalized = optionalText(value, maxLength);
        if (normalized == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        }
        return normalized;
    }

    private static String requiredModelText(String value, String message, int maxLength) {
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

    private static String limit(String value, int maxLength) {
        String normalized = optionalText(value, maxLength);
        return normalized == null ? "" : normalized;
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

    private static Function<String, String> defaultModelCaller(ObjectProvider<ChatClient.Builder> builderProvider) {
        return prompt -> builderProvider.getObject().build().prompt().user(prompt).call().content();
    }
}
