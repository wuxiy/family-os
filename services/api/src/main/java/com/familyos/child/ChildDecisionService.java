package com.familyos.child;

import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.memory.FamilyMemory;
import com.familyos.memory.MemoryRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import com.familyos.task.FamilyTask;
import com.familyos.task.TaskDraft;
import com.familyos.task.TaskRepository;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ChildDecisionService {
    private static final int QUERY_MAX_LENGTH = 240;
    private static final int SOURCE_LIMIT = 8;
    private static final int TEXT_MAX_LENGTH = 240;
    private static final Set<String> CHILD_TASK_SOURCES = Set.of(
            "child_rule_review", "child_weekly_rule_review", "child_regulation_review");

    private final ChildTopicRepository topics;
    private final ChildPlaybookRepository playbooks;
    private final ChildReviewRepository ruleReviews;
    private final ChildRegulationReviewRepository regulationReviews;
    private final FamilyRepository families;
    private final MemberRepository members;
    private final MemoryRepository memories;
    private final TaskRepository tasks;
    private final PromptLoader promptLoader;
    private final boolean cloudAllowed;
    private final boolean fakeResponseEnabled;
    private final boolean providerConfigured;
    private final Function<String, String> modelCaller;
    private final Clock clock;

    @Autowired
    public ChildDecisionService(
            ChildTopicRepository topics,
            ChildPlaybookRepository playbooks,
            ChildReviewRepository ruleReviews,
            ChildRegulationReviewRepository regulationReviews,
            FamilyRepository families,
            MemberRepository members,
            MemoryRepository memories,
            TaskRepository tasks,
            PromptLoader promptLoader,
            @Value("${familyos.ai.cloud-allowed:true}") boolean cloudAllowed,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${familyos.ai.provider-configured:}") String apiKey,
            Clock clock,
            ObjectProvider<ChatClient.Builder> chatClientBuilder) {
        this(topics, playbooks, ruleReviews, regulationReviews, families, members, memories, tasks, promptLoader,
                cloudAllowed, fakeResponseEnabled, fakeResponseEnabled || (apiKey != null && !apiKey.isBlank()),
                defaultModelCaller(chatClientBuilder), clock);
    }

    ChildDecisionService(
            ChildTopicRepository topics,
            ChildPlaybookRepository playbooks,
            ChildReviewRepository ruleReviews,
            ChildRegulationReviewRepository regulationReviews,
            FamilyRepository families,
            MemberRepository members,
            MemoryRepository memories,
            TaskRepository tasks,
            PromptLoader promptLoader,
            boolean cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            Clock clock) {
        this.topics = topics;
        this.playbooks = playbooks;
        this.ruleReviews = ruleReviews;
        this.regulationReviews = regulationReviews;
        this.families = families;
        this.members = members;
        this.memories = memories;
        this.tasks = tasks;
        this.promptLoader = promptLoader;
        this.cloudAllowed = cloudAllowed;
        this.fakeResponseEnabled = fakeResponseEnabled;
        this.providerConfigured = providerConfigured;
        this.modelCaller = modelCaller;
        this.clock = clock;
    }

    public ChildDecisionContext context(Long familyId, ChildDecisionContextRequest req) {
        SearchRequest search = normalizeRequest(familyId, req == null ? null : req.childMemberId(), req == null ? null : req.query());
        List<RankedSource> ranked = searchSources(familyId, search.childMemberId(), search.query());
        List<ChildDecisionSource> sources = ranked.stream()
                .sorted(RankedSource.ORDER)
                .limit(SOURCE_LIMIT)
                .map(RankedSource::source)
                .toList();
        return new ChildDecisionContext(search.childMemberId(), search.query(), sources, ranked.size() > SOURCE_LIMIT);
    }

    public ChildDecisionDraft draft(Long familyId, ChildDecisionDraftRequest req) {
        if (!cloudAllowed) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        SearchRequest search = normalizeRequest(familyId, req == null ? null : req.childMemberId(), req == null ? null : req.query());
        Family family = requireFamily(familyId);
        List<RankedSource> ranked = searchSources(familyId, search.childMemberId(), search.query());
        List<ChildDecisionSource> sources = ranked.stream()
                .sorted(RankedSource.ORDER)
                .limit(SOURCE_LIMIT)
                .map(RankedSource::source)
                .toList();
        if (sources.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "暂时没有找到可用于决策的家庭经验");
        }
        ChildDecisionDraftOutput output = fakeResponseEnabled
                ? fakeOutput(search.query(), sources)
                : callModel(family, search, sources);
        ChildDecisionDraftOutput normalized = normalizeOutput(output, sources);
        String sensitivity = highestSensitivity(sources);
        TaskDraft taskDraft = new TaskDraft(
                normalized.nextActionTitle(),
                taskDescription(search.query(), normalized, sources),
                familyToday(family).plusDays(1),
                null,
                null,
                sensitivity,
                "ai_inbox",
                null,
                normalized.confidence(),
                normalized.clarificationQuestion());
        return new ChildDecisionDraft(search.childMemberId(), search.query(), sources, normalized.facts(),
                normalized.possibleReasons(), normalized.nextActionDescription(), normalized.suggestedWords(),
                normalized.observation(), normalized.confidence(), normalized.clarificationQuestion(), taskDraft);
    }

    private List<RankedSource> searchSources(Long familyId, Long childId, String query) {
        Map<Long, String> topicNames = topics.findByFamilyId(familyId, "active").stream()
                .filter(topic -> topic.childMemberId().equals(childId))
                .collect(Collectors.toMap(ChildGrowthTopic::id, ChildGrowthTopic::title, (first, second) -> first));
        List<RankedSource> results = new ArrayList<>();

        for (ChildRulePlaybook playbook : playbooks.findActiveByFamilyId(familyId)) {
            if (!childTopicMatches(playbook.topicId(), topicNames)) continue;
            String text = join(playbook.title(), playbook.goal(), playbook.scenario(), playbook.actionSteps(),
                    playbook.scripts(), playbook.avoidances(), playbook.fallbackSteps(), playbook.successSignal(), playbook.evidenceSummary());
            addMatch(results, new ChildDecisionSource("rule_playbook", playbook.id(),
                    topicNames.get(playbook.topicId()) + " · " + playbook.title(),
                    excerpt(join(playbook.actionSteps(), playbook.scripts(), playbook.successSignal())),
                    date(playbook.updatedAt(), familyId), "private", null), text, query, 80);
        }
        for (ChildRuleReview review : ruleReviews.findRecentByFamily(familyId, 40)) {
            if (!topicNames.containsKey(review.topicId())) continue;
            String text = join(review.summary(), review.possibleReasons(), review.whatWorked(), review.whatToAdjust(),
                    review.tomorrowActionTitle(), review.tomorrowActionSteps(), review.decisionReason());
            addMatch(results, new ChildDecisionSource("rule_review", review.id(),
                    topicNames.get(review.topicId()) + " · 复盘", excerpt(join(review.summary(), review.whatWorked(), review.tomorrowActionTitle())),
                    review.reviewDate(), "private", null), text, query, 65);
        }
        for (ChildRegulationReview review : regulationReviews.findRecentByFamilyAndChild(familyId, childId, 20)) {
            String text = join(review.facts(), review.possibleTriggers(), review.connectionScript(), review.boundaryScript(),
                    review.repairAction(), review.nextObservation(), review.supportNote());
            addMatch(results, new ChildDecisionSource("regulation_review", review.id(), "情绪共调 · 复盘",
                    excerpt(join(review.connectionScript(), review.boundaryScript(), review.repairAction(), review.nextObservation())),
                    review.windowEnd(), "private", null), text, query, 75);
        }
        for (FamilyMemory memory : memories.findByFamilyIdOrderByOccurredDateDesc(familyId)) {
            String text = join(memory.title(), memory.content(), memory.tags());
            addMatch(results, new ChildDecisionSource("family_memory", memory.id(), memory.title(), excerpt(memory.content()),
                    memory.occurredDate(), memory.sensitivityLevel(), null), text, query, 55);
        }
        for (FamilyTask task : tasks.findCompleted(familyId)) {
            if (!CHILD_TASK_SOURCES.contains(task.sourceType())) continue;
            String text = join(task.title(), task.description(), task.feedbackNote(), task.status());
            addMatch(results, new ChildDecisionSource("task_feedback", task.id(), task.title(),
                    excerpt(task.feedbackNote() == null ? task.description() : task.feedbackNote()),
                    date(task.updatedAt(), familyId), task.sensitivityLevel(), null), text, query, 45);
        }
        return results;
    }

    private ChildDecisionDraftOutput callModel(Family family, SearchRequest search, List<ChildDecisionSource> sources) {
        if (!providerConfigured) {
            throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                    "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        }
        BeanOutputConverter<ChildDecisionDraftOutput> converter = new BeanOutputConverter<>(ChildDecisionDraftOutput.class);
        String prompt = promptLoader.childDecision()
                .replace("{context}", decisionContext(search, sources))
                .replace("{outputSchema}", converter.getFormat());
        try {
            ChildDecisionDraftOutput output = converter.convert(extractJson(modelCaller.apply(prompt)));
            if (output == null) throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回决策草稿为空");
            return output;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析决策草稿失败: " + e.getMessage());
        }
    }

    private ChildDecisionDraftOutput fakeOutput(String query, List<ChildDecisionSource> sources) {
        ChildDecisionSource first = sources.getFirst();
        return new ChildDecisionDraftOutput(
                List.of("过去经验中有一条与“" + query + "”相近的记录：" + first.title()),
                List.of("当下场景可能与过去记录中的触发条件相似，仍需要在下一次继续观察"),
                "下次先做：复用“" + first.title() + "”中的一个小步骤",
                "先只执行一个步骤，完成后再决定是否增加其他要求。",
                "我知道你现在很难受，我们先做这一小步。",
                "观察先连接并只做一个小步骤后，恢复是否更快。",
                sources.size() >= 2 ? 0.78 : 0.56,
                sources.size() >= 2 ? null : "下一次可以补充：当时发生在什么转换或要求之后？");
    }

    private ChildDecisionDraftOutput normalizeOutput(ChildDecisionDraftOutput output, List<ChildDecisionSource> sources) {
        if (output == null) throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "决策草稿为空");
        List<String> facts = list(output.facts(), "事实最多 6 项");
        if (facts.isEmpty()) facts = List.of("找到 " + sources.size() + " 条相关家庭经验");
        List<String> reasons = list(output.possibleReasons(), "可能原因最多 6 项");
        String title = required(output.nextActionTitle(), "模型未提供下一步行动", 120);
        String description = required(output.nextActionDescription(), "模型未提供行动说明", 1000);
        String words = required(output.suggestedWords(), "模型未提供建议话术", 500);
        String observation = required(output.observation(), "模型未提供观察点", 500);
        return new ChildDecisionDraftOutput(facts, reasons, title, description, words, observation,
                Math.max(0, Math.min(1, output.confidence())), optional(output.clarificationQuestion(), 500));
    }

    private String decisionContext(SearchRequest search, List<ChildDecisionSource> sources) {
        StringBuilder context = new StringBuilder("# childDecision\nquery: ").append(search.query())
                .append("\nchildMemberId: ").append(search.childMemberId()).append("\n");
        for (ChildDecisionSource source : sources) {
            context.append("\n# source\ntype: ").append(source.sourceType()).append("\nid: ").append(source.sourceId())
                    .append("\ntitle: ").append(source.title()).append("\ndate: ").append(source.occurredDate())
                    .append("\nsensitivity: ").append(source.sensitivityLevel()).append("\nexcerpt: ").append(source.excerpt()).append("\n");
        }
        return context.toString();
    }

    private String taskDescription(String query, ChildDecisionDraftOutput output, List<ChildDecisionSource> sources) {
        return "来自家庭决策记忆：" + query + "\n\n行动说明：" + output.nextActionDescription()
                + "\n\n建议话术：" + output.suggestedWords() + "\n\n观察：" + output.observation()
                + "\n\n依据：" + sources.stream().map(ChildDecisionSource::title).collect(Collectors.joining("、"));
    }

    private void addMatch(List<RankedSource> results, ChildDecisionSource source, String text, String query, int baseScore) {
        int score = matchScore(text, query);
        if (score > 0) {
            results.add(new RankedSource(new ChildDecisionSource(source.sourceType(), source.sourceId(), source.title(),
                    source.excerpt(), source.occurredDate(), source.sensitivityLevel(),
                    score >= 100 ? "内容直接提到你的问题" : "与问题中的关键词相关"),
                    baseScore + score, source.occurredDate() == null ? LocalDate.MIN : source.occurredDate()));
        }
    }

    private static int matchScore(String text, String query) {
        String target = normalize(text);
        String normalizedQuery = normalize(query);
        if (target.contains(normalizedQuery)) return 100;
        int score = 0;
        for (String term : terms(query)) {
            if (term.length() > 1 && target.contains(term)) score += 20;
        }
        if (score == 0 && normalizedQuery.length() >= 2) {
            for (int i = 0; i < normalizedQuery.length() - 1; i++) {
                if (target.contains(normalizedQuery.substring(i, i + 2))) score += 5;
            }
        }
        return score;
    }

    private static List<String> terms(String query) {
        return List.of(query.split("[\\s，。！？、,.!?；;：:]+"));
    }

    private SearchRequest normalizeRequest(Long familyId, Long childMemberId, String query) {
        requireFamily(familyId);
        Long childId = childMemberId == null ? defaultChildMemberId(familyId) : validateChildMember(familyId, childMemberId);
        String normalizedQuery = required(query, "请先输入想查找的家庭场景", QUERY_MAX_LENGTH);
        return new SearchRequest(childId, normalizedQuery);
    }

    private Family requireFamily(Long familyId) {
        return families.findById(familyId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
    }

    private Long defaultChildMemberId(Long familyId) {
        return members.findByFamilyId(familyId).stream().filter(member -> "child".equals(member.role())).map(Member::id)
                .findFirst().orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "请先在设置中添加孩子成员"));
    }

    private Long validateChildMember(Long familyId, Long memberId) {
        Member member = members.findByFamilyId(familyId).stream().filter(item -> item.id().equals(memberId)).findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "孩子成员不属于当前家庭"));
        if (!"child".equals(member.role())) throw new BusinessException(ErrorCode.VALIDATION_ERROR, "决策记忆必须关联孩子成员");
        return member.id();
    }

    private LocalDate familyToday(Family family) {
        return LocalDate.now(clock.withZone(familyZone(family)));
    }

    private LocalDate date(Instant value, Long familyId) {
        return value == null ? null : value.atZone(familyZone(requireFamily(familyId))).toLocalDate();
    }

    private ZoneId familyZone(Family family) {
        try {
            return ZoneId.of(family.timezone());
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }

    private static boolean childTopicMatches(Long topicId, Map<Long, String> topicNames) {
        return topicNames.containsKey(topicId);
    }

    private static String highestSensitivity(List<ChildDecisionSource> sources) {
        if (sources.stream().anyMatch(source -> "sensitive".equals(source.sensitivityLevel()))) return "sensitive";
        if (sources.stream().anyMatch(source -> "private".equals(source.sensitivityLevel()))) return "private";
        return "normal";
    }

    private static String join(Object... values) {
        StringBuilder text = new StringBuilder();
        for (Object value : values) {
            if (value == null) continue;
            if (value instanceof Iterable<?> iterable) {
                for (Object item : iterable) if (item != null) text.append(' ').append(item);
            } else {
                text.append(' ').append(value);
            }
        }
        return text.toString();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private static String excerpt(String value) {
        String text = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        return text.length() <= TEXT_MAX_LENGTH ? text : text.substring(0, TEXT_MAX_LENGTH - 1) + "…";
    }

    private static List<String> list(List<String> values, String message) {
        if (values == null) return List.of();
        LinkedHashSet<String> result = values.stream().filter(value -> value != null && !value.isBlank())
                .map(String::trim).collect(Collectors.toCollection(LinkedHashSet::new));
        if (result.size() > 6) throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        return List.copyOf(result);
    }

    private static String required(String value, String message, int max) {
        String result = optional(value, max);
        if (result == null) throw new BusinessException(ErrorCode.AI_PARSE_FAILED, message);
        return result;
    }

    private static String optional(String value, int max) {
        if (value == null || value.isBlank()) return null;
        String result = value.trim();
        if (result.length() > max) throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "AI 输出内容过长");
        return result;
    }

    private static Function<String, String> defaultModelCaller(ObjectProvider<ChatClient.Builder> provider) {
        return prompt -> provider.getObject().build().prompt().user(prompt).call().content();
    }

    private static String extractJson(String raw) {
        if (raw == null) throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型没有返回内容");
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) trimmed = trimmed.substring(firstNewline + 1, lastFence).trim();
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        return start >= 0 && end > start ? trimmed.substring(start, end + 1) : trimmed;
    }

    private record SearchRequest(Long childMemberId, String query) {}

    private record RankedSource(ChildDecisionSource source, int score, LocalDate date) {
        private static final Comparator<RankedSource> ORDER = Comparator.comparingInt(RankedSource::score).reversed()
                .thenComparing(RankedSource::date, Comparator.reverseOrder());
    }

}
