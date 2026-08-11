package com.familyos.copilot;

import com.familyos.ai.CloudPermission;
import com.familyos.ai.AiModelGateway;
import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import com.familyos.task.TaskDraft;
import com.familyos.task.TaskDraftOutput;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ActionDraftService {
    private static final int INPUT_MAX_LENGTH = 1000;
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int DESCRIPTION_MAX_LENGTH = 2000;
    private static final int QUESTION_MAX_LENGTH = 240;
    private static final int ITEM_MAX_LENGTH = 200;
    private static final int QUANTITY_MAX_LENGTH = 40;
    private static final int NOTE_MAX_LENGTH = 500;
    private static final int DRAFT_ITEM_LIMIT = 20;
    private static final double CONFIDENCE_THRESHOLD = 0.7;
    private static final Set<String> INTENTS = Set.of("task", "list", "question");
    private static final Set<String> PREFERRED_TYPES = Set.of("task", "list");
    private static final Set<String> LIST_TYPES = Set.of("shopping", "packing", "medical", "activity", "other");
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");

    private final FamilyRepository families;
    private final MemberRepository members;
    private final PromptLoader promptLoader;
    private final BooleanSupplier cloudAllowed;
    private final boolean fakeResponseEnabled;
    private final boolean providerConfigured;
    private final Function<String, String> modelCaller;
    private final AiModelGateway aiGateway;
    private final Clock clock;

    @Autowired
    public ActionDraftService(
            FamilyRepository families,
            MemberRepository members,
            PromptLoader promptLoader,
            CloudPermission cloudPermission,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${familyos.ai.provider-configured:}") String apiKey,
            Clock clock,
            ObjectProvider<ChatClient.Builder> chatClientBuilder,
            AiModelGateway aiGateway) {
        this(
                families,
                members,
                promptLoader,
                cloudPermission::isAllowed,
                fakeResponseEnabled,
                fakeResponseEnabled || (apiKey != null && !apiKey.isBlank()),
                defaultModelCaller(chatClientBuilder),
                clock,
                aiGateway);
    }

    ActionDraftService(
            FamilyRepository families,
            MemberRepository members,
            PromptLoader promptLoader,
            BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            Clock clock) {
        this(families, members, promptLoader, cloudAllowed, fakeResponseEnabled, providerConfigured, modelCaller,
                clock, AiModelGateway.direct());
    }

    private ActionDraftService(
            FamilyRepository families,
            MemberRepository members,
            PromptLoader promptLoader,
            BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            Clock clock,
            AiModelGateway aiGateway) {
        this.families = families;
        this.members = members;
        this.promptLoader = promptLoader;
        this.cloudAllowed = cloudAllowed;
        this.fakeResponseEnabled = fakeResponseEnabled;
        this.providerConfigured = providerConfigured;
        this.modelCaller = modelCaller;
        this.aiGateway = aiGateway;
        this.clock = clock;
    }

    public ActionDraft create(Long familyId, ActionDraftRequest request) {
        Family family = requireFamily(familyId);
        String input = requiredText(
                request == null ? null : request.input(),
                "请输入要交代的家庭事务",
                INPUT_MAX_LENGTH,
                ErrorCode.VALIDATION_ERROR);
        String preferredType = normalizePreferredType(request == null ? null : request.preferredType());
        LocalDate today = familyToday(family);
        if (!cloudAllowed.getAsBoolean()) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        if (fakeResponseEnabled) {
            return fakeDraft(input, preferredType, today);
        }
        if (!providerConfigured) {
            throw new BusinessException(
                    ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                    "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        }

        List<Member> memberList = members.findByFamilyId(familyId);
        BeanOutputConverter<ActionDraftOutput> converter = new BeanOutputConverter<>(ActionDraftOutput.class);
        String prompt = promptLoader.actionDraft()
                .replace("{context}", context(family, memberList, input, preferredType, today))
                .replace("{outputSchema}", converter.getFormat());
        String raw;
        try {
            raw = aiGateway.call("action-draft", prompt, modelCaller);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_CALL_FAILED, "调用模型失败: " + e.getMessage());
        }
        try {
            ActionDraftOutput output = converter.convert(extractJson(raw));
            if (output == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回行动草稿为空");
            }
            return normalize(output, memberList, today);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析行动草稿失败: " + e.getMessage());
        }
    }

    private ActionDraft normalize(ActionDraftOutput output, List<Member> memberList, LocalDate today) {
        String intent = normalizeIntent(output.intent());
        double confidence = normalizeConfidence(output.confidence());
        int payloadCount = (output.taskDraft() == null ? 0 : 1) + (output.listDraft() == null ? 0 : 1);
        if ("question".equals(intent) || confidence < CONFIDENCE_THRESHOLD) {
            if (payloadCount > 0 && "question".equals(intent)) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "澄清结果不能同时包含业务草稿");
            }
            return questionDraft(
                    confidence,
                    optionalText(output.summary(), QUESTION_MAX_LENGTH),
                    optionalText(output.question(), QUESTION_MAX_LENGTH));
        }
        if (payloadCount != 1) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型必须且只能返回一个业务草稿");
        }
        if ("task".equals(intent)) {
            if (output.taskDraft() == null || output.listDraft() != null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "任务意图与草稿类型不一致");
            }
            TaskDraft task = normalizeTask(output.taskDraft(), memberList, today, confidence);
            return new ActionDraft(
                    UUID.randomUUID().toString(),
                    "task",
                    confidence,
                    summary(output.summary(), "已整理为一条家庭任务。"),
                    task,
                    null,
                    null);
        }
        if (output.listDraft() == null || output.taskDraft() != null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "清单意图与草稿类型不一致");
        }
        ListDraft list = normalizeList(output.listDraft());
        return new ActionDraft(
                UUID.randomUUID().toString(),
                "list",
                confidence,
                summary(output.summary(), "已整理为一张家庭准备清单。"),
                null,
                list,
                null);
    }

    private TaskDraft normalizeTask(
            TaskDraftOutput output,
            List<Member> memberList,
            LocalDate today,
            double confidence) {
        Long assignedMemberId = output.assignedMemberId();
        if (assignedMemberId != null
                && memberList.stream().map(Member::id).noneMatch(assignedMemberId::equals)) {
            assignedMemberId = null;
        }
        return new TaskDraft(
                requiredText(output.title(), "模型返回缺少任务标题", TITLE_MAX_LENGTH, ErrorCode.AI_PARSE_FAILED),
                optionalText(output.description(), DESCRIPTION_MAX_LENGTH),
                output.dueDate() == null ? today : output.dueDate(),
                output.dueTime(),
                assignedMemberId,
                normalizeSensitivity(output.sensitivityLevel()),
                "ai_inbox",
                null,
                confidence,
                optionalText(output.clarificationQuestion(), QUESTION_MAX_LENGTH));
    }

    private ListDraft normalizeList(ListDraftOutput output) {
        if (output.items() == null || output.items().isEmpty()) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回的清单没有条目");
        }
        if (output.items().size() > DRAFT_ITEM_LIMIT) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回的清单超过 20 项");
        }
        List<ListDraftItem> items = new ArrayList<>();
        for (ListDraftItem item : output.items()) {
            if (item == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回了空清单条目");
            }
            items.add(new ListDraftItem(
                    requiredText(item.content(), "模型返回了空清单条目", ITEM_MAX_LENGTH, ErrorCode.AI_PARSE_FAILED),
                    optionalText(item.quantity(), QUANTITY_MAX_LENGTH),
                    optionalText(item.note(), NOTE_MAX_LENGTH)));
        }
        return new ListDraft(
                requiredText(output.title(), "模型返回缺少清单标题", TITLE_MAX_LENGTH, ErrorCode.AI_PARSE_FAILED),
                normalizeListType(output.listType()),
                output.targetDate(),
                normalizeSensitivity(output.sensitivityLevel()),
                List.copyOf(items));
    }

    private ActionDraft fakeDraft(String input, String preferredType, LocalDate today) {
        String intent = preferredType == null ? fakeIntent(input) : preferredType;
        if ("question".equals(intent)) {
            return questionDraft(
                    0.45,
                    "需要确认整理类型。",
                    "这句话既像一个任务，也像一张准备清单。你想先整理哪一种？");
        }
        if ("task".equals(intent)) {
            TaskDraft task = new TaskDraft(
                    limit(input, TITLE_MAX_LENGTH),
                    null,
                    input.contains("明天") ? today.plusDays(1) : today,
                    null,
                    null,
                    "normal",
                    "ai_inbox",
                    null,
                    0.82,
                    null);
            return new ActionDraft(
                    UUID.randomUUID().toString(),
                    "task",
                    0.82,
                    "已整理为一条家庭任务。",
                    task,
                    null,
                    null);
        }
        boolean medical = containsAny(input, "体检", "就医", "医院");
        boolean activity = containsAny(input, "公园", "活动", "户外");
        boolean shopping = containsAny(input, "采购", "买", "购物");
        String listType = medical ? "medical" : activity ? "activity" : shopping ? "shopping" : "packing";
        List<ListDraftItem> items = fakeItems(medical, activity, shopping);
        ListDraft list = new ListDraft(
                medical ? "体检材料准备" : activity ? "家庭活动准备" : shopping ? "家庭采购清单" : "家庭准备清单",
                listType,
                input.contains("明天") ? today.plusDays(1) : null,
                medical ? "private" : "normal",
                items);
        return new ActionDraft(
                UUID.randomUUID().toString(),
                "list",
                0.86,
                "已整理为一张家庭准备清单。",
                null,
                list,
                null);
    }

    private static List<ListDraftItem> fakeItems(boolean medical, boolean activity, boolean shopping) {
        if (medical) {
            return List.of(
                    new ListDraftItem("身份证件", null, null),
                    new ListDraftItem("医保卡", null, null),
                    new ListDraftItem("已有检查材料", null, null),
                    new ListDraftItem("水杯", null, null));
        }
        if (activity) {
            return List.of(
                    new ListDraftItem("水杯", null, null),
                    new ListDraftItem("纸巾", null, null),
                    new ListDraftItem("遮阳或防雨用品", null, null));
        }
        if (shopping) {
            return List.of(
                    new ListDraftItem("确认需要补充的物品", null, null),
                    new ListDraftItem("核对数量", null, null));
        }
        return List.of(
                new ListDraftItem("确认必要物品", null, null),
                new ListDraftItem("检查随身证件", null, null),
                new ListDraftItem("准备备用用品", null, null));
    }

    private static String fakeIntent(String input) {
        if (containsAny(input, "日历", "日程", "行程", "餐食计划", "例行")
                || input.length() < 4
                || input.contains("安排一件事")) {
            return "question";
        }
        if (containsAny(input, "清单", "列一下", "列出", "要带", "准备哪些", "材料", "采购")) {
            return "list";
        }
        return "task";
    }

    private static ActionDraft questionDraft(double confidence, String summary, String question) {
        String normalizedQuestion = question == null
                ? "你想把这件事按任务整理，还是按清单整理？"
                : question;
        return new ActionDraft(null, "question", confidence, summary(summary, "需要补充一个选择。"), null, null,
                normalizedQuestion);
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

    private static String context(
            Family family,
            List<Member> memberList,
            String input,
            String preferredType,
            LocalDate today) {
        StringBuilder sb = new StringBuilder();
        sb.append("# family\n");
        sb.append("timezone: ").append(family.timezone()).append("\n");
        sb.append("localDate: ").append(today).append("\n");
        sb.append("preferredType: ").append(preferredType == null ? "none" : preferredType).append("\n\n");
        sb.append("# members\n");
        for (Member member : memberList) {
            sb.append("- id ").append(member.id())
                    .append(" name ").append(limit(member.displayName(), 80))
                    .append(" role ").append(limit(member.role(), 80))
                    .append("\n");
        }
        sb.append("\n# userInput\n").append(input).append("\n");
        return sb.toString();
    }

    private static String normalizePreferredType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (!PREFERRED_TYPES.contains(normalized)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "偏好草稿类型无效");
        }
        return normalized;
    }

    private static String normalizeIntent(String value) {
        String normalized = value == null ? "" : value.trim();
        if (!INTENTS.contains(normalized)) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回的行动类型无效");
        }
        return normalized;
    }

    private static String normalizeListType(String value) {
        String normalized = value == null ? "" : value.trim();
        return LIST_TYPES.contains(normalized) ? normalized : "other";
    }

    private static String normalizeSensitivity(String value) {
        String normalized = value == null ? "" : value.trim();
        return SENSITIVITIES.contains(normalized) ? normalized : "normal";
    }

    private static double normalizeConfidence(Double value) {
        if (value == null) {
            return CONFIDENCE_THRESHOLD;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static String summary(String value, String fallback) {
        String normalized = optionalText(value, QUESTION_MAX_LENGTH);
        return normalized == null ? fallback : normalized;
    }

    private static String requiredText(
            String value,
            String message,
            int maxLength,
            ErrorCode code) {
        String normalized = optionalText(value, maxLength);
        if (normalized == null) {
            throw new BusinessException(code, message);
        }
        return normalized;
    }

    private static String optionalText(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private static String limit(String value, int maxLength) {
        String normalized = optionalText(value, maxLength);
        return normalized == null ? "" : normalized;
    }

    private static boolean containsAny(String value, String... needles) {
        for (String needle : needles) {
            if (value.contains(needle)) {
                return true;
            }
        }
        return false;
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
