package com.familyos.child;

import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.journal.DailyJournal;
import com.familyos.journal.JournalRepository;
import com.familyos.journal.JournalRequest;
import com.familyos.journal.JournalService;
import com.familyos.memory.CandidateRepository;
import com.familyos.memory.MemoryCandidate;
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
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChildService {
    private static final int TITLE_MAX_LENGTH = 80;
    private static final int RULE_MAX_LENGTH = 120;
    private static final int DETAIL_MAX_LENGTH = 1000;
    private static final int SUMMARY_MAX_LENGTH = 2000;
    private static final int LIST_ITEM_MAX_LENGTH = 240;
    private static final Set<String> TOPIC_STATUSES = Set.of("active", "archived");
    private static final Set<String> INTENSITIES = Set.of("low", "medium", "high");
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");
    private static final Set<String> EXPERIMENT_STATUSES = Set.of("active", "completed", "paused", "archived");
    private static final Set<String> DECISIONS = Set.of("continue", "adjust", "pause");

    private final ChildTopicRepository topics;
    private final ChildEntryRepository entries;
    private final ChildReviewRepository reviews;
    private final ChildExperimentRepository experiments;
    private final FamilyRepository families;
    private final MemberRepository members;
    private final JournalService journalService;
    private final JournalRepository journalRepository;
    private final TaskRepository tasks;
    private final CandidateRepository candidates;
    private final MemoryRepository memories;
    private final PromptLoader promptLoader;
    private final boolean cloudAllowed;
    private final boolean fakeResponseEnabled;
    private final boolean providerConfigured;
    private final Function<String, String> modelCaller;
    private final Clock clock;

    @Autowired
    public ChildService(
            ChildTopicRepository topics,
            ChildEntryRepository entries,
            ChildReviewRepository reviews,
            ChildExperimentRepository experiments,
            FamilyRepository families,
            MemberRepository members,
            JournalService journalService,
            JournalRepository journalRepository,
            TaskRepository tasks,
            CandidateRepository candidates,
            MemoryRepository memories,
            PromptLoader promptLoader,
            @Value("${familyos.ai.cloud-allowed:true}") boolean cloudAllowed,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${spring.ai.deepseek.api-key:}") String apiKey,
            Clock clock,
            ObjectProvider<ChatClient.Builder> chatClientBuilder) {
        this(topics, entries, reviews, experiments, families, members, journalService, journalRepository, tasks, candidates,
                memories, promptLoader, cloudAllowed, fakeResponseEnabled,
                fakeResponseEnabled || (apiKey != null && !apiKey.isBlank()),
                defaultModelCaller(chatClientBuilder), clock);
    }

    ChildService(
            ChildTopicRepository topics,
            ChildEntryRepository entries,
            ChildReviewRepository reviews,
            ChildExperimentRepository experiments,
            FamilyRepository families,
            MemberRepository members,
            JournalService journalService,
            JournalRepository journalRepository,
            TaskRepository tasks,
            CandidateRepository candidates,
            MemoryRepository memories,
            PromptLoader promptLoader,
            boolean cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            Clock clock) {
        this.topics = topics;
        this.entries = entries;
        this.reviews = reviews;
        this.experiments = experiments;
        this.families = families;
        this.members = members;
        this.journalService = journalService;
        this.journalRepository = journalRepository;
        this.tasks = tasks;
        this.candidates = candidates;
        this.memories = memories;
        this.promptLoader = promptLoader;
        this.cloudAllowed = cloudAllowed;
        this.fakeResponseEnabled = fakeResponseEnabled;
        this.providerConfigured = providerConfigured;
        this.modelCaller = modelCaller;
        this.clock = clock;
    }

    public List<ChildGrowthTopic> listTopics(Long familyId, String status) {
        String normalizedStatus = status == null || status.isBlank()
                ? "active"
                : validateEnum(status, TOPIC_STATUSES, "规则主题状态无效");
        return topics.findByFamilyId(familyId, normalizedStatus);
    }

    public ChildGrowthTopic findTopic(Long familyId, Long topicId) {
        return requireTopic(familyId, topicId);
    }

    @Transactional
    public ChildGrowthTopic createTopic(Long familyId, ChildTopicRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则主题不能为空");
        }
        Long childMemberId = req.childMemberId() == null
                ? defaultChildMemberId(familyId)
                : validateChildMember(familyId, req.childMemberId());
        Instant now = Instant.now(clock);
        return topics.insert(new ChildGrowthTopic(
                null,
                familyId,
                childMemberId,
                requiredText(req.title(), "规则主题标题不能为空", TITLE_MAX_LENGTH, "规则主题最多 80 字"),
                "rule_building",
                optionalText(req.description(), DETAIL_MAX_LENGTH, "规则主题描述最多 1000 字"),
                "active",
                now,
                now));
    }

    @Transactional
    public ChildGrowthTopic updateTopic(Long familyId, Long topicId, ChildTopicRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则主题不能为空");
        }
        ChildGrowthTopic existing = requireTopic(familyId, topicId);
        Long childMemberId = req.childMemberId() == null
                ? existing.childMemberId()
                : validateChildMember(familyId, req.childMemberId());
        ChildGrowthTopic updated = new ChildGrowthTopic(
                existing.id(),
                existing.familyId(),
                childMemberId,
                req.title() == null
                        ? existing.title()
                        : requiredText(req.title(), "规则主题标题不能为空", TITLE_MAX_LENGTH, "规则主题最多 80 字"),
                existing.category(),
                req.description() == null
                        ? existing.description()
                        : optionalText(req.description(), DETAIL_MAX_LENGTH, "规则主题描述最多 1000 字"),
                existing.status(),
                existing.createdAt(),
                Instant.now(clock));
        return topics.update(updated);
    }

    @Transactional
    public ChildGrowthTopic archiveTopic(Long familyId, Long topicId) {
        ChildGrowthTopic existing = requireTopic(familyId, topicId);
        return topics.update(new ChildGrowthTopic(
                existing.id(),
                existing.familyId(),
                existing.childMemberId(),
                existing.title(),
                existing.category(),
                existing.description(),
                "archived",
                existing.createdAt(),
                Instant.now(clock)));
    }

    public ChildRuleExperiment currentExperiment(Long familyId, Long topicId) {
        requireTopic(familyId, topicId);
        return experiments.findCurrentByTopic(familyId, topicId).orElse(null);
    }

    @Transactional
    public ChildRuleExperiment createExperiment(Long familyId, Long topicId, ChildRuleExperimentRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则实验不能为空");
        }
        ChildGrowthTopic topic = requireTopic(familyId, topicId);
        if (!"active".equals(topic.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "只能为进行中的规则主题创建实验");
        }
        Long sourceReviewId = req.createdFromReviewId() == null ? null : requireReview(familyId, req.createdFromReviewId()).id();
        LocalDate startDate = req.startDate() == null ? familyToday(familyId) : req.startDate();
        Instant now = Instant.now(clock);
        return experiments.insert(new ChildRuleExperiment(
                null,
                familyId,
                topic.id(),
                requiredText(req.title(), "实验标题不能为空", RULE_MAX_LENGTH, "实验标题最多 120 字"),
                requiredText(req.hypothesis(), "实验假设不能为空", DETAIL_MAX_LENGTH, "实验假设最多 1000 字"),
                requiredTextList(req.strategySteps(), "至少需要一个实验做法"),
                requiredText(req.successSignal(), "成功信号不能为空", DETAIL_MAX_LENGTH, "成功信号最多 1000 字"),
                startDate,
                req.endDate(),
                "active",
                sourceReviewId,
                now,
                now));
    }

    @Transactional
    public ChildRuleExperiment updateExperiment(Long familyId, Long experimentId, ChildRuleExperimentRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则实验不能为空");
        }
        ChildRuleExperiment existing = requireExperiment(familyId, experimentId);
        Long sourceReviewId = req.createdFromReviewId() == null
                ? existing.createdFromReviewId()
                : requireReview(familyId, req.createdFromReviewId()).id();
        return experiments.update(new ChildRuleExperiment(
                existing.id(),
                existing.familyId(),
                existing.topicId(),
                req.title() == null
                        ? existing.title()
                        : requiredText(req.title(), "实验标题不能为空", RULE_MAX_LENGTH, "实验标题最多 120 字"),
                req.hypothesis() == null
                        ? existing.hypothesis()
                        : requiredText(req.hypothesis(), "实验假设不能为空", DETAIL_MAX_LENGTH, "实验假设最多 1000 字"),
                req.strategySteps() == null ? existing.strategySteps() : requiredTextList(req.strategySteps(), "至少需要一个实验做法"),
                req.successSignal() == null
                        ? existing.successSignal()
                        : requiredText(req.successSignal(), "成功信号不能为空", DETAIL_MAX_LENGTH, "成功信号最多 1000 字"),
                req.startDate() == null ? existing.startDate() : req.startDate(),
                req.endDate() == null ? existing.endDate() : req.endDate(),
                existing.status(),
                sourceReviewId,
                existing.createdAt(),
                Instant.now(clock)));
    }

    @Transactional
    public ChildRuleExperiment pauseExperiment(Long familyId, Long experimentId) {
        return finishExperiment(familyId, experimentId, "paused");
    }

    @Transactional
    public ChildRuleExperiment completeExperiment(Long familyId, Long experimentId) {
        return finishExperiment(familyId, experimentId, "completed");
    }

    public List<ChildGrowthEntry> listEntries(Long familyId, Long topicId, LocalDate dateFrom, LocalDate dateTo) {
        if (topicId != null) {
            requireTopic(familyId, topicId);
        }
        return entries.findByFamilyId(familyId, topicId, dateFrom, dateTo);
    }

    public ChildGrowthEntry findEntry(Long familyId, Long entryId) {
        return requireEntry(familyId, entryId);
    }

    @Transactional
    public ChildGrowthEntry createEntry(Long familyId, ChildGrowthEntryRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "小小少年记录不能为空");
        }
        ChildGrowthTopic topic = requireTopic(familyId, req.topicId());
        LocalDate entryDate = req.entryDate() == null ? familyToday(familyId) : req.entryDate();
        if (entryDate.isAfter(familyToday(familyId))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "记录日期不能晚于今天");
        }
        String content = requiredText(req.content(), "记录内容不能为空", 5000, "记录内容不能超过 5000 字");
        String ruleName = requiredText(req.ruleName(), "规则名称不能为空", RULE_MAX_LENGTH, "规则名称最多 120 字");
        String scene = optionalText(req.scene(), DETAIL_MAX_LENGTH, "场景最多 1000 字");
        String childReaction = optionalText(req.childReaction(), DETAIL_MAX_LENGTH, "孩子反应最多 1000 字");
        String parentResponse = optionalText(req.parentResponse(), DETAIL_MAX_LENGTH, "家长处理最多 1000 字");
        String outcome = optionalText(req.outcome(), DETAIL_MAX_LENGTH, "结果最多 1000 字");
        String nextObservation = optionalText(req.nextObservation(), DETAIL_MAX_LENGTH, "继续观察最多 1000 字");
        requireAtLeastTwoDetails(scene, childReaction, parentResponse, outcome);
        String intensity = req.intensity() == null || req.intensity().isBlank()
                ? null
                : validateEnum(req.intensity(), INTENSITIES, "强度无效");
        boolean aiAllowed = req.aiAllowed() == null || req.aiAllowed();
        boolean memoryAllowed = req.memoryCandidateAllowed() == null || req.memoryCandidateAllowed();
        String sensitivity = normalizeEnum(req.sensitivityLevel(), SENSITIVITIES, "normal", "敏感等级无效");

        DailyJournal journal = journalService.create(familyId, new JournalRequest(
                entryDate,
                null,
                content,
                List.of(topic.childMemberId()),
                List.of("育儿"),
                null,
                false,
                outcome,
                nextObservation,
                sensitivity,
                aiAllowed,
                memoryAllowed));
        Instant now = Instant.now(clock);
        return entries.insert(new ChildGrowthEntry(
                null,
                familyId,
                topic.id(),
                journal.id(),
                entryDate,
                ruleName,
                scene,
                childReaction,
                parentResponse,
                outcome,
                nextObservation,
                intensity,
                now,
                now));
    }

    @Transactional
    public ChildGrowthEntry updateEntry(Long familyId, Long entryId, ChildGrowthEntryRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "小小少年记录不能为空");
        }
        ChildGrowthEntry existing = requireEntry(familyId, entryId);
        Long topicId = req.topicId() == null ? existing.topicId() : requireTopic(familyId, req.topicId()).id();
        String ruleName = req.ruleName() == null
                ? existing.ruleName()
                : requiredText(req.ruleName(), "规则名称不能为空", RULE_MAX_LENGTH, "规则名称最多 120 字");
        String scene = req.scene() == null
                ? existing.scene()
                : optionalText(req.scene(), DETAIL_MAX_LENGTH, "场景最多 1000 字");
        String childReaction = req.childReaction() == null
                ? existing.childReaction()
                : optionalText(req.childReaction(), DETAIL_MAX_LENGTH, "孩子反应最多 1000 字");
        String parentResponse = req.parentResponse() == null
                ? existing.parentResponse()
                : optionalText(req.parentResponse(), DETAIL_MAX_LENGTH, "家长处理最多 1000 字");
        String outcome = req.outcome() == null
                ? existing.outcome()
                : optionalText(req.outcome(), DETAIL_MAX_LENGTH, "结果最多 1000 字");
        requireAtLeastTwoDetails(scene, childReaction, parentResponse, outcome);
        String intensity = req.intensity() == null
                ? existing.intensity()
                : optionalEnum(req.intensity(), INTENSITIES, "强度无效");
        return entries.update(new ChildGrowthEntry(
                existing.id(),
                existing.familyId(),
                topicId,
                existing.journalId(),
                req.entryDate() == null ? existing.entryDate() : req.entryDate(),
                ruleName,
                scene,
                childReaction,
                parentResponse,
                outcome,
                req.nextObservation() == null
                        ? existing.nextObservation()
                        : optionalText(req.nextObservation(), DETAIL_MAX_LENGTH, "继续观察最多 1000 字"),
                intensity,
                existing.createdAt(),
                Instant.now(clock)));
    }

    public ChildEntryDraft draftEntryFromText(Long familyId, ChildEntryDraftRequest req) {
        if (!cloudAllowed) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "自然语言记录不能为空");
        }
        ChildGrowthTopic topic = requireTopic(familyId, req.topicId());
        Family family = requireFamily(familyId);
        LocalDate entryDate = req.entryDate() == null ? familyToday(family) : req.entryDate();
        if (entryDate.isAfter(familyToday(family))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "记录日期不能晚于今天");
        }
        String text = requiredText(req.text(), "自然语言记录不能为空", 3000, "自然语言记录最多 3000 字");
        ChildEntryDraftOutput output = fakeResponseEnabled
                ? fakeEntryDraftOutput(topic, text)
                : callEntryDraftModel(family, topic, currentExperiment(familyId, topic.id()), entryDate, text);
        ChildEntryDraftOutput normalized = normalizeEntryDraftOutput(output);
        ChildGrowthEntryRequest draft = new ChildGrowthEntryRequest(
                topic.id(),
                entryDate,
                text,
                normalized.ruleName() == null ? topic.title() : normalized.ruleName(),
                normalized.scene(),
                normalized.childReaction(),
                normalized.parentResponse(),
                normalized.outcome(),
                normalized.nextObservation(),
                normalized.intensity(),
                true,
                true,
                "normal");
        return new ChildEntryDraft(draft, normalized.confidence() == null ? 0.7 : normalized.confidence(), normalized.missingFields());
    }

    public ChildTopicFacts topicFacts(Long familyId, Long topicId, Integer days) {
        ChildGrowthTopic topic = requireTopic(familyId, topicId);
        int windowDays = days == null ? 7 : days;
        if (windowDays < 1 || windowDays > 30) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "事实窗口必须在 1-30 天之间");
        }
        LocalDate today = familyToday(familyId);
        LocalDate from = today.minusDays(windowDays - 1L);
        List<ChildGrowthEntry> recent = entries.findRecentByTopic(familyId, topic.id(), from, today);
        List<ChildRuleReview> recentReviews = reviews.findRecentByTopic(familyId, topic.id(), today.minusDays(30), today);
        Set<Long> reviewIds = new HashSet<>(recentReviews.stream().map(ChildRuleReview::id).toList());
        List<FamilyTask> feedbackTasks = tasks.findByFamilyId(familyId, null, null).stream()
                .filter(task -> "child_rule_review".equals(task.sourceType()))
                .filter(task -> task.sourceId() != null && reviewIds.contains(task.sourceId()))
                .filter(task -> task.feedbackScore() != null || task.feedbackNote() != null)
                .limit(5)
                .toList();
        return new ChildTopicFacts(
                topic,
                experiments.findCurrentByTopic(familyId, topic.id()).orElse(null),
                recent,
                feedbackTasks,
                factPatterns(topic, recent, feedbackTasks),
                workedResponses(recent),
                stuckPoints(recent));
    }

    @Transactional
    public ChildRuleReview createReview(Long familyId, Long topicId) {
        if (!cloudAllowed) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        ChildGrowthTopic topic = requireTopic(familyId, topicId);
        Family family = requireFamily(familyId);
        LocalDate today = familyToday(family);
        List<ChildGrowthEntry> recent = entries.findRecentByTopic(familyId, topicId, today.minusDays(6), today).stream()
                .filter(entry -> journalRepository.findById(entry.journalId()).map(DailyJournal::aiAllowed).orElse(false))
                .limit(10)
                .toList();
        if (recent.isEmpty()) {
            throw new BusinessException(ErrorCode.NO_AI_ELIGIBLE_JOURNALS, "没有可用于 AI 复盘的小小少年记录");
        }
        ChildRuleExperiment experiment = experiments.findCurrentByTopic(familyId, topic.id()).orElse(null);
        ChildRuleReviewOutput output = fakeResponseEnabled
                ? fakeReviewOutput(topic, recent, experiment)
                : callReviewModel(family, topic, recent, experiment);
        ChildRuleReviewOutput normalized = normalizeReviewOutput(output);
        Instant now = Instant.now(clock);
        return reviews.insert(new ChildRuleReview(
                null,
                familyId,
                topic.id(),
                today,
                recent.stream().map(ChildGrowthEntry::id).toList(),
                normalized.summary(),
                normalized.possibleReasons(),
                normalized.whatWorked(),
                normalized.whatToAdjust(),
                normalized.tomorrowAction().title(),
                normalized.tomorrowAction().steps(),
                experiment == null ? null : experiment.id(),
                normalized.decision(),
                normalized.decisionReason(),
                null,
                now,
                now));
    }

    public ChildRuleReview latestReview(Long familyId, Long topicId) {
        requireTopic(familyId, topicId);
        return reviews.findLatestByTopic(familyId, topicId).orElse(null);
    }

    public TaskDraft taskDraftFromReview(Long familyId, Long reviewId) {
        ChildRuleReview review = requireReview(familyId, reviewId);
        if (review.taskId() != null || tasks.findByFamilyIdAndSource(familyId, "child_rule_review", reviewId).isPresent()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这次复盘已转为任务");
        }
        String description = "来自小小少年规则复盘：\n" + review.summary() + "\n\n步骤：\n"
                + numbered(review.tomorrowActionSteps())
                + (review.decision() == null ? "" : "\n\n决策：" + decisionLabel(review.decision()) + " - " + value(review.decisionReason()));
        return new TaskDraft(
                review.tomorrowActionTitle(),
                description,
                review.reviewDate().plusDays(1),
                null,
                null,
                "normal",
                "child_rule_review",
                review.id(),
                1.0,
                null);
    }

    @Transactional
    public List<MemoryCandidate> memoryCandidatesFromReview(Long familyId, Long reviewId) {
        ChildRuleReview review = requireReview(familyId, reviewId);
        ChildGrowthTopic topic = requireTopic(familyId, review.topicId());
        List<Long> sourceJournalIds = review.sourceEntryIds().stream()
                .map(entryId -> entries.findByIdAndFamilyId(entryId, familyId).orElse(null))
                .filter(entry -> entry != null)
                .map(ChildGrowthEntry::journalId)
                .filter(journalId -> journalRepository.findById(journalId)
                        .filter(DailyJournal::aiAllowed)
                        .filter(DailyJournal::memoryCandidateAllowed)
                        .isPresent())
                .distinct()
                .toList();
        if (sourceJournalIds.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "没有可进入成长记忆候选的来源记录");
        }
        candidates.deletePendingBySource("child_rule_review", review.id());
        Instant now = Instant.now(clock);
        MemoryCandidate candidate = new MemoryCandidate(
                null,
                familyId,
                null,
                "child_rule_review",
                review.id(),
                review.reviewDate(),
                sourceJournalIds,
                "规则建立进展：" + topic.title(),
                review.summary(),
                "这次复盘体现了孩子在规则建立上的阶段性变化。",
                "normal",
                "pending",
                now,
                now);
        return List.of(candidates.save(candidate));
    }

    public ChildHomeInsight homeInsight(Long familyId) {
        LocalDate today = familyToday(familyId);
        ChildRuleReview latestReview = reviews.findLatestByFamily(familyId).orElse(null);
        if (latestReview != null) {
            ChildGrowthTopic topic = topics.findByIdAndFamilyId(latestReview.topicId(), familyId).orElse(null);
            ChildRuleExperiment experiment = topic == null ? null : experiments.findCurrentByTopic(familyId, topic.id()).orElse(null);
            int count = topic == null
                    ? 0
                    : entries.countRecentByTopic(familyId, topic.id(), today.minusDays(6), today);
            String prompt = experiment == null
                    ? "明天建议只坚持一个规则：" + latestReview.tomorrowActionTitle()
                    : "当前实验：" + experiment.title() + "。今日只做一个行动：" + latestReview.tomorrowActionTitle();
            return new ChildHomeInsight(topic, experiment, latestReview, count, prompt);
        }
        ChildGrowthTopic topic = topics.findByFamilyId(familyId, "active").stream().findFirst().orElse(null);
        if (topic == null) {
            return new ChildHomeInsight(null, null, null, 0, "先建立一个规则主题，例如玩具收纳或睡前规则。");
        }
        ChildRuleExperiment experiment = experiments.findCurrentByTopic(familyId, topic.id()).orElse(null);
        int count = entries.countRecentByTopic(familyId, topic.id(), today.minusDays(6), today);
        String prompt = experiment != null
                ? "当前实验：" + experiment.title() + "。晚上复盘今天是否有效。"
                : count == 0 ? "记录一次规则事件，晚上再复盘。" : "已有记录，可以生成一次规则复盘。";
        return new ChildHomeInsight(topic, experiment, null, count, prompt);
    }

    private ChildRuleReviewOutput callReviewModel(
            Family family,
            ChildGrowthTopic topic,
            List<ChildGrowthEntry> recent,
            ChildRuleExperiment experiment) {
        if (!providerConfigured) {
            throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                    "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        }
        BeanOutputConverter<ChildRuleReviewOutput> converter = new BeanOutputConverter<>(ChildRuleReviewOutput.class);
        String prompt = promptLoader.childRuleReview()
                .replace("{context}", reviewContext(family, topic, recent, experiment))
                .replace("{outputSchema}", converter.getFormat());
        String raw;
        try {
            raw = modelCaller.apply(prompt);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_CALL_FAILED, "调用模型失败: " + e.getMessage());
        }
        try {
            ChildRuleReviewOutput output = converter.convert(extractJson(raw));
            if (output == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回复盘为空");
            }
            return output;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析规则复盘失败: " + e.getMessage());
        }
    }

    private String reviewContext(
            Family family,
            ChildGrowthTopic topic,
            List<ChildGrowthEntry> recent,
            ChildRuleExperiment experiment) {
        StringBuilder sb = new StringBuilder();
        sb.append("# family\n")
                .append("name: ").append(family.name()).append("\n")
                .append("timezone: ").append(family.timezone()).append("\n");
        sb.append("\n# child\n");
        members.findByFamilyId(family.id()).stream()
                .filter(member -> member.id().equals(topic.childMemberId()))
                .findFirst()
                .ifPresent(member -> sb.append("id: ").append(member.id())
                        .append("\nname: ").append(member.displayName())
                        .append("\nstage: 2岁\n"));
        sb.append("\n# ruleTopic\n")
                .append("title: ").append(topic.title()).append("\n")
                .append("category: 规则建立\n");
        sb.append("\n# currentExperiment\n");
        if (experiment == null) {
            sb.append("none\n");
        } else {
            sb.append("title: ").append(experiment.title()).append("\n")
                    .append("hypothesis: ").append(experiment.hypothesis()).append("\n")
                    .append("successSignal: ").append(experiment.successSignal()).append("\n")
                    .append("strategySteps: ").append(String.join(" / ", experiment.strategySteps())).append("\n")
                    .append("startDate: ").append(experiment.startDate()).append("\n");
        }
        sb.append("\n# recentEntries\n");
        for (ChildGrowthEntry entry : recent) {
            sb.append("- entryId ").append(entry.id())
                    .append(" date ").append(entry.entryDate())
                    .append(" rule ").append(entry.ruleName())
                    .append(" scene ").append(value(entry.scene()))
                    .append(" childReaction ").append(value(entry.childReaction()))
                    .append(" parentResponse ").append(value(entry.parentResponse()))
                    .append(" outcome ").append(value(entry.outcome()))
                    .append(" nextObservation ").append(value(entry.nextObservation()))
                    .append("\n");
        }
        sb.append("\n# relatedTaskFeedback\n");
        tasks.findByFamilyId(family.id(), null, null).stream()
                .filter(task -> task.feedbackScore() != null)
                .filter(task -> task.description() != null && task.description().contains(topic.title()))
                .limit(5)
                .forEach(task -> sb.append("- ")
                        .append(task.status())
                        .append(" score ").append(task.feedbackScore())
                        .append(" note ").append(value(task.feedbackNote()))
                        .append("\n"));
        sb.append("\n# relatedMemories\n");
        memories.findByFamilyIdOrderByOccurredDateDesc(family.id()).stream()
                .filter(memory -> memory.title().contains(topic.title()) || memory.content().contains(topic.title()))
                .limit(5)
                .forEach(memory -> sb.append("- ")
                        .append(memory.occurredDate())
                        .append(" ")
                        .append(limit(memory.title(), LIST_ITEM_MAX_LENGTH))
                        .append(": ")
                        .append(limit(memory.content(), LIST_ITEM_MAX_LENGTH))
                        .append("\n"));
        return sb.toString();
    }

    private ChildEntryDraftOutput callEntryDraftModel(
            Family family,
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            LocalDate entryDate,
            String text) {
        if (!providerConfigured) {
            throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                    "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        }
        BeanOutputConverter<ChildEntryDraftOutput> converter = new BeanOutputConverter<>(ChildEntryDraftOutput.class);
        String prompt = promptLoader.childEntryDraft()
                .replace("{context}", entryDraftContext(family, topic, experiment, entryDate, text))
                .replace("{outputSchema}", converter.getFormat());
        String raw;
        try {
            raw = modelCaller.apply(prompt);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_CALL_FAILED, "调用模型失败: " + e.getMessage());
        }
        try {
            ChildEntryDraftOutput output = converter.convert(extractJson(raw));
            if (output == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回记录草稿为空");
            }
            return output;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析记录草稿失败: " + e.getMessage());
        }
    }

    private String entryDraftContext(
            Family family,
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            LocalDate entryDate,
            String text) {
        StringBuilder sb = new StringBuilder();
        sb.append("# family\n")
                .append("name: ").append(family.name()).append("\n")
                .append("timezone: ").append(family.timezone()).append("\n");
        sb.append("\n# ruleTopic\n")
                .append("title: ").append(topic.title()).append("\n")
                .append("entryDate: ").append(entryDate).append("\n");
        sb.append("\n# currentExperiment\n");
        if (experiment == null) {
            sb.append("none\n");
        } else {
            sb.append("title: ").append(experiment.title()).append("\n")
                    .append("hypothesis: ").append(experiment.hypothesis()).append("\n")
                    .append("strategySteps: ").append(String.join(" / ", experiment.strategySteps())).append("\n");
        }
        sb.append("\n# rawText\n").append(text).append("\n");
        return sb.toString();
    }

    private static ChildRuleReviewOutput fakeReviewOutput(
            ChildGrowthTopic topic,
            List<ChildGrowthEntry> recent,
            ChildRuleExperiment experiment) {
        ChildGrowthEntry latest = recent.get(0);
        String decision = experiment == null ? "adjust" : "continue";
        String decisionReason = experiment == null
                ? "还没有当前实验，建议先把明天行动作为一个可观察的小实验。"
                : "最近记录显示当前实验仍有可观察价值，先保持同一个做法再看一次反馈。";
        return new ChildRuleReviewOutput(
                "最近的卡点集中在“" + topic.title() + "”。孩子在“" + value(latest.scene()) + "”中出现了“"
                        + value(latest.childReaction()) + "”，需要更清晰、可预期的过渡。",
                List.of("规则发生在孩子还没完成当前活动时，切换成本较高。", "2 岁阶段更需要稳定顺序和少量选择。"),
                List.of("先共情再给选择，比直接命令更容易降低抵触。"),
                List.of("提前预告规则开始时间，减少突然中断。"),
                new ChildRuleReviewOutput.TomorrowAction(
                        "提前 10 分钟预告" + topic.title(),
                        List.of("开始前 10 分钟提醒一次。", "给出两个可接受选择。", "完成后立即兑现后续安排。")),
                decision,
                decisionReason,
                List.of());
    }

    private static ChildEntryDraftOutput fakeEntryDraftOutput(ChildGrowthTopic topic, String text) {
        String reaction = text.contains("哭") || text.contains("闹") ? "哭闹或抗拒" : "需要继续观察";
        String response = text.contains("选择") ? "给出可接受选择" : "家长进行了引导";
        String outcome = text.contains("好了") || text.contains("完成") || text.contains("平复")
                ? "较快平复或完成规则"
                : "结果需要继续观察";
        return new ChildEntryDraftOutput(
                topic.title(),
                limit(text, 180),
                reaction,
                response,
                outcome,
                "明天继续观察同一规则实验是否更稳定。",
                "medium",
                0.72,
                List.of());
    }

    private static ChildRuleReviewOutput normalizeReviewOutput(ChildRuleReviewOutput output) {
        ChildRuleReviewOutput.TomorrowAction action = output.tomorrowAction();
        if (action == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回缺少明日行动");
        }
        return new ChildRuleReviewOutput(
                requiredModelText(output.summary(), "模型返回缺少复盘总结", SUMMARY_MAX_LENGTH),
                textList(output.possibleReasons(), LIST_ITEM_MAX_LENGTH),
                textList(output.whatWorked(), LIST_ITEM_MAX_LENGTH),
                textList(output.whatToAdjust(), LIST_ITEM_MAX_LENGTH),
                new ChildRuleReviewOutput.TomorrowAction(
                        requiredModelText(action.title(), "模型返回缺少明日行动标题", RULE_MAX_LENGTH),
                        textList(action.steps(), LIST_ITEM_MAX_LENGTH)),
                normalizeDecision(output.decision()),
                modelText(output.decisionReason(), LIST_ITEM_MAX_LENGTH),
                textList(output.riskFlags(), LIST_ITEM_MAX_LENGTH));
    }

    private ChildEntryDraftOutput normalizeEntryDraftOutput(ChildEntryDraftOutput output) {
        String intensity = output.intensity() == null || output.intensity().isBlank()
                ? "medium"
                : validateEnum(output.intensity(), INTENSITIES, "强度无效");
        double confidence = output.confidence() == null ? 0.7 : Math.max(0, Math.min(1, output.confidence()));
        return new ChildEntryDraftOutput(
                modelText(output.ruleName(), RULE_MAX_LENGTH),
                modelText(output.scene(), DETAIL_MAX_LENGTH),
                modelText(output.childReaction(), DETAIL_MAX_LENGTH),
                modelText(output.parentResponse(), DETAIL_MAX_LENGTH),
                modelText(output.outcome(), DETAIL_MAX_LENGTH),
                modelText(output.nextObservation(), DETAIL_MAX_LENGTH),
                intensity,
                confidence,
                textList(output.missingFields(), LIST_ITEM_MAX_LENGTH));
    }

    private ChildGrowthTopic requireTopic(Long familyId, Long topicId) {
        if (topicId == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则主题不能为空");
        }
        return topics.findByIdAndFamilyId(topicId, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "规则主题不存在"));
    }

    private ChildRuleExperiment finishExperiment(Long familyId, Long experimentId, String status) {
        ChildRuleExperiment existing = requireExperiment(familyId, experimentId);
        String normalizedStatus = validateEnum(status, EXPERIMENT_STATUSES, "规则实验状态无效");
        return experiments.update(new ChildRuleExperiment(
                existing.id(),
                existing.familyId(),
                existing.topicId(),
                existing.title(),
                existing.hypothesis(),
                existing.strategySteps(),
                existing.successSignal(),
                existing.startDate(),
                existing.endDate() == null ? familyToday(familyId) : existing.endDate(),
                normalizedStatus,
                existing.createdFromReviewId(),
                existing.createdAt(),
                Instant.now(clock)));
    }

    private ChildGrowthEntry requireEntry(Long familyId, Long entryId) {
        return entries.findByIdAndFamilyId(entryId, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "小小少年记录不存在"));
    }

    private ChildRuleReview requireReview(Long familyId, Long reviewId) {
        return reviews.findByIdAndFamilyId(reviewId, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "规则复盘不存在"));
    }

    private ChildRuleExperiment requireExperiment(Long familyId, Long experimentId) {
        return experiments.findByIdAndFamilyId(experimentId, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "规则实验不存在"));
    }

    private Family requireFamily(Long familyId) {
        return families.findById(familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
    }

    private Long defaultChildMemberId(Long familyId) {
        return members.findByFamilyId(familyId).stream()
                .filter(member -> "child".equals(member.role()))
                .map(Member::id)
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "请先在设置中添加孩子成员"));
    }

    private Long validateChildMember(Long familyId, Long memberId) {
        Member member = members.findByFamilyId(familyId).stream()
                .filter(item -> item.id().equals(memberId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "孩子成员不属于当前家庭"));
        if (!"child".equals(member.role())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "小小少年主题必须关联孩子成员");
        }
        return member.id();
    }

    private LocalDate familyToday(Long familyId) {
        return familyToday(requireFamily(familyId));
    }

    private LocalDate familyToday(Family family) {
        try {
            return LocalDate.now(clock.withZone(ZoneId.of(family.timezone())));
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }

    private static Function<String, String> defaultModelCaller(ObjectProvider<ChatClient.Builder> builderProvider) {
        return prompt -> builderProvider.getObject().build().prompt().user(prompt).call().content();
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
        return start >= 0 && end > start ? trimmed.substring(start, end + 1) : trimmed;
    }

    private static void requireAtLeastTwoDetails(String... values) {
        long count = List.of(values).stream().filter(value -> value != null && !value.isBlank()).count();
        if (count < 2) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "场景、孩子反应、家长处理、结果至少填写两项");
        }
    }

    private static String requiredText(String value, String blankMessage, int maxLength, String longMessage) {
        String normalized = optionalText(value, maxLength, longMessage);
        if (normalized == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, blankMessage);
        }
        return normalized;
    }

    private static String optionalText(String value, int maxLength, String longMessage) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, longMessage);
        }
        return trimmed;
    }

    private static String requiredModelText(String value, String message, int maxLength) {
        String normalized = modelText(value, maxLength);
        if (normalized == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, message);
        }
        return normalized;
    }

    private static String modelText(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            return null;
        }
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private static List<String> textList(List<String> values, int maxLength) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String value : values) {
            String text = modelText(value, maxLength);
            if (text != null) {
                normalized.add(text);
            }
        }
        return List.copyOf(normalized);
    }

    private static List<String> requiredTextList(List<String> values, String blankMessage) {
        List<String> normalized = textList(values, LIST_ITEM_MAX_LENGTH);
        if (normalized.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, blankMessage);
        }
        return normalized;
    }

    private static List<String> factPatterns(
            ChildGrowthTopic topic,
            List<ChildGrowthEntry> recent,
            List<FamilyTask> feedbackTasks) {
        if (recent.isEmpty()) {
            return List.of("最近 7 天还没有“" + topic.title() + "”相关记录。");
        }
        LinkedHashSet<String> facts = new LinkedHashSet<>();
        facts.add("最近 " + recent.size() + " 条记录都围绕“" + topic.title() + "”。");
        long highCount = recent.stream().filter(entry -> "high".equals(entry.intensity())).count();
        if (highCount > 0) {
            facts.add("其中 " + highCount + " 条强度较高，复盘时优先看触发场景。");
        }
        if (!feedbackTasks.isEmpty()) {
            double average = feedbackTasks.stream()
                    .filter(task -> task.feedbackScore() != null)
                    .mapToInt(FamilyTask::feedbackScore)
                    .average()
                    .orElse(0);
            if (average > 0) {
                facts.add("最近任务反馈平均 " + Math.round(average * 10.0) / 10.0 + " 分。");
            }
        }
        return List.copyOf(facts);
    }

    private static List<String> workedResponses(List<ChildGrowthEntry> recent) {
        return recent.stream()
                .filter(entry -> entry.parentResponse() != null && !entry.parentResponse().isBlank())
                .filter(entry -> entry.outcome() != null && !entry.outcome().isBlank())
                .map(entry -> value(entry.parentResponse()) + " -> " + value(entry.outcome()))
                .distinct()
                .limit(3)
                .toList();
    }

    private static List<String> stuckPoints(List<ChildGrowthEntry> recent) {
        return recent.stream()
                .filter(entry -> entry.childReaction() != null && !entry.childReaction().isBlank())
                .map(ChildGrowthEntry::childReaction)
                .map(ChildService::value)
                .distinct()
                .limit(3)
                .toList();
    }

    private static String normalizeDecision(String decision) {
        if (decision == null || decision.isBlank()) {
            return null;
        }
        return validateEnum(decision, DECISIONS, "复盘决策无效");
    }

    private static String decisionLabel(String decision) {
        return switch (decision) {
            case "continue" -> "继续";
            case "adjust" -> "调整";
            case "pause" -> "暂停";
            default -> "未定";
        };
    }

    private static String optionalEnum(String value, Set<String> allowed, String message) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return validateEnum(value, allowed, message);
    }

    private static String normalizeEnum(String value, Set<String> allowed, String fallback, String message) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return validateEnum(value, allowed, message);
    }

    private static String validateEnum(String value, Set<String> allowed, String message) {
        String normalized = value == null ? "" : value.trim();
        if (!allowed.contains(normalized)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        }
        return normalized;
    }

    private static String numbered(List<String> values) {
        StringBuilder sb = new StringBuilder();
        int index = 1;
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                sb.append(index++).append(". ").append(value.trim()).append("\n");
            }
        }
        return sb.toString().trim();
    }

    private static String limit(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    private static String value(String value) {
        return value == null || value.isBlank() ? "未记录" : value.trim();
    }
}
