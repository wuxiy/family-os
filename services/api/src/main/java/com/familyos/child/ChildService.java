package com.familyos.child;

import com.familyos.ai.AiModelGateway;
import com.familyos.ai.AiWriteBoundary;
import com.familyos.ai.CloudPermission;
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
import java.util.function.BooleanSupplier;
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
    private static final Set<String> DECISIONS = Set.of("continue", "adjust", "pause", "stabilize");
    private static final Set<String> PLAYBOOK_STATUSES = Set.of("active", "superseded", "archived");
    private static final int PLAYBOOK_LIST_MAX_ITEMS = 8;

    private final ChildTopicRepository topics;
    private final ChildEntryRepository entries;
    private final ChildReviewRepository reviews;
    private final ChildExperimentRepository experiments;
    private final ChildPlaybookRepository playbooks;
    private final ChildWeeklyReviewRepository weeklyReviews;
    private final FamilyRepository families;
    private final MemberRepository members;
    private final JournalService journalService;
    private final JournalRepository journalRepository;
    private final TaskRepository tasks;
    private final CandidateRepository candidates;
    private final MemoryRepository memories;
    private final PromptLoader promptLoader;
    private final BooleanSupplier cloudAllowed;
    private final boolean fakeResponseEnabled;
    private final boolean providerConfigured;
    private final Function<String, String> modelCaller;
    private final AiModelGateway aiGateway;
    private final AiWriteBoundary aiWrites;
    private final Clock clock;

    @Autowired
    public ChildService(
            ChildTopicRepository topics,
            ChildEntryRepository entries,
            ChildReviewRepository reviews,
            ChildExperimentRepository experiments,
            ChildPlaybookRepository playbooks,
            ChildWeeklyReviewRepository weeklyReviews,
            FamilyRepository families,
            MemberRepository members,
            JournalService journalService,
            JournalRepository journalRepository,
            TaskRepository tasks,
            CandidateRepository candidates,
            MemoryRepository memories,
            PromptLoader promptLoader,
            CloudPermission cloudPermission,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${familyos.ai.provider-configured:}") String apiKey,
            Clock clock,
            ObjectProvider<ChatClient.Builder> chatClientBuilder,
            AiModelGateway aiGateway,
            AiWriteBoundary aiWrites) {
        this(topics, entries, reviews, experiments, playbooks, weeklyReviews, families, members, journalService, journalRepository,
                tasks, candidates, memories, promptLoader, cloudPermission::isAllowed, fakeResponseEnabled,
                fakeResponseEnabled || (apiKey != null && !apiKey.isBlank()),
                defaultModelCaller(chatClientBuilder), clock, aiGateway, aiWrites);
    }

    ChildService(
            ChildTopicRepository topics,
            ChildEntryRepository entries,
            ChildReviewRepository reviews,
            ChildExperimentRepository experiments,
            ChildPlaybookRepository playbooks,
            ChildWeeklyReviewRepository weeklyReviews,
            FamilyRepository families,
            MemberRepository members,
            JournalService journalService,
            JournalRepository journalRepository,
            TaskRepository tasks,
            CandidateRepository candidates,
            MemoryRepository memories,
            PromptLoader promptLoader,
            BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            Clock clock) {
        this(topics, entries, reviews, experiments, playbooks, weeklyReviews, families, members, journalService,
                journalRepository, tasks, candidates, memories, promptLoader, cloudAllowed, fakeResponseEnabled,
                providerConfigured, modelCaller, clock, AiModelGateway.direct(), AiWriteBoundary.direct());
    }

    private ChildService(
            ChildTopicRepository topics,
            ChildEntryRepository entries,
            ChildReviewRepository reviews,
            ChildExperimentRepository experiments,
            ChildPlaybookRepository playbooks,
            ChildWeeklyReviewRepository weeklyReviews,
            FamilyRepository families,
            MemberRepository members,
            JournalService journalService,
            JournalRepository journalRepository,
            TaskRepository tasks,
            CandidateRepository candidates,
            MemoryRepository memories,
            PromptLoader promptLoader,
            BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            Clock clock,
            AiModelGateway aiGateway,
            AiWriteBoundary aiWrites) {
        this.topics = topics;
        this.entries = entries;
        this.reviews = reviews;
        this.experiments = experiments;
        this.playbooks = playbooks;
        this.weeklyReviews = weeklyReviews;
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
        this.aiGateway = aiGateway;
        this.aiWrites = aiWrites;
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

    public ChildRulePlaybook currentPlaybook(Long familyId, Long topicId) {
        requireTopic(familyId, topicId);
        return playbooks.findCurrentByTopic(familyId, topicId).orElse(null);
    }

    @Transactional
    public ChildRulePlaybook createPlaybook(Long familyId, Long topicId, ChildRulePlaybookRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则剧本不能为空");
        }
        ChildGrowthTopic topic = requireTopic(familyId, topicId);
        if (!"active".equals(topic.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "只能为进行中的规则主题创建剧本");
        }
        ChildRulePlaybook current = playbooks.findCurrentByTopic(familyId, topic.id()).orElse(null);
        Instant now = Instant.now(clock);
        if (current != null) {
            playbooks.supersedeCurrentByTopic(familyId, topic.id(), now);
        }
        Long experimentId = req.experimentId() == null
                ? experiments.findCurrentByTopic(familyId, topic.id()).map(ChildRuleExperiment::id).orElse(null)
                : validateExperimentForTopic(familyId, req.experimentId(), topic.id());
        Long sourceReviewId = req.createdFromReviewId() == null
                ? null
                : validateReviewForTopic(familyId, req.createdFromReviewId(), topic.id());
        return playbooks.insert(new ChildRulePlaybook(
                null,
                familyId,
                topic.id(),
                experimentId,
                requiredText(req.title(), "剧本标题不能为空", RULE_MAX_LENGTH, "剧本标题最多 120 字"),
                requiredText(req.goal(), "剧本目标不能为空", DETAIL_MAX_LENGTH, "剧本目标最多 1000 字"),
                optionalText(req.scenario(), DETAIL_MAX_LENGTH, "适用场景最多 1000 字"),
                requiredPlaybookList(req.actionSteps(), "至少需要一个行动步骤"),
                playbookList(req.scripts()),
                playbookList(req.avoidances()),
                requiredPlaybookList(req.fallbackSteps(), "至少需要一个抗拒时 fallback"),
                requiredText(req.successSignal(), "成功信号不能为空", DETAIL_MAX_LENGTH, "成功信号最多 1000 字"),
                optionalText(req.evidenceSummary(), SUMMARY_MAX_LENGTH, "证据摘要最多 2000 字"),
                "active",
                current == null ? 1 : current.version() + 1,
                sourceReviewId,
                now,
                now));
    }

    @Transactional
    public ChildRulePlaybook updatePlaybook(Long familyId, Long playbookId, ChildRulePlaybookRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则剧本不能为空");
        }
        ChildRulePlaybook existing = requirePlaybook(familyId, playbookId);
        Long experimentId = req.experimentId() == null
                ? existing.experimentId()
                : validateExperimentForTopic(familyId, req.experimentId(), existing.topicId());
        Long sourceReviewId = req.createdFromReviewId() == null
                ? existing.createdFromReviewId()
                : validateReviewForTopic(familyId, req.createdFromReviewId(), existing.topicId());
        return playbooks.update(new ChildRulePlaybook(
                existing.id(),
                existing.familyId(),
                existing.topicId(),
                experimentId,
                req.title() == null
                        ? existing.title()
                        : requiredText(req.title(), "剧本标题不能为空", RULE_MAX_LENGTH, "剧本标题最多 120 字"),
                req.goal() == null
                        ? existing.goal()
                        : requiredText(req.goal(), "剧本目标不能为空", DETAIL_MAX_LENGTH, "剧本目标最多 1000 字"),
                req.scenario() == null
                        ? existing.scenario()
                        : optionalText(req.scenario(), DETAIL_MAX_LENGTH, "适用场景最多 1000 字"),
                req.actionSteps() == null
                        ? existing.actionSteps()
                        : requiredPlaybookList(req.actionSteps(), "至少需要一个行动步骤"),
                req.scripts() == null ? existing.scripts() : playbookList(req.scripts()),
                req.avoidances() == null ? existing.avoidances() : playbookList(req.avoidances()),
                req.fallbackSteps() == null
                        ? existing.fallbackSteps()
                        : requiredPlaybookList(req.fallbackSteps(), "至少需要一个抗拒时 fallback"),
                req.successSignal() == null
                        ? existing.successSignal()
                        : requiredText(req.successSignal(), "成功信号不能为空", DETAIL_MAX_LENGTH, "成功信号最多 1000 字"),
                req.evidenceSummary() == null
                        ? existing.evidenceSummary()
                        : optionalText(req.evidenceSummary(), SUMMARY_MAX_LENGTH, "证据摘要最多 2000 字"),
                validateEnum(existing.status(), PLAYBOOK_STATUSES, "规则剧本状态无效"),
                existing.version() + 1,
                sourceReviewId,
                existing.createdAt(),
                Instant.now(clock)));
    }

    @Transactional
    public ChildRulePlaybook archivePlaybook(Long familyId, Long playbookId) {
        ChildRulePlaybook existing = requirePlaybook(familyId, playbookId);
        return playbooks.update(new ChildRulePlaybook(
                existing.id(),
                existing.familyId(),
                existing.topicId(),
                existing.experimentId(),
                existing.title(),
                existing.goal(),
                existing.scenario(),
                existing.actionSteps(),
                existing.scripts(),
                existing.avoidances(),
                existing.fallbackSteps(),
                existing.successSignal(),
                existing.evidenceSummary(),
                "archived",
                existing.version(),
                existing.createdFromReviewId(),
                existing.createdAt(),
                Instant.now(clock)));
    }

    public ChildRulePlaybookDraft draftPlaybookFromReview(
            Long familyId,
            Long topicId,
            ChildRulePlaybookDraftRequest req) {
        if (!cloudAllowed.getAsBoolean()) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        ChildGrowthTopic topic = requireTopic(familyId, topicId);
        Family family = requireFamily(familyId);
        int days = req == null || req.days() == null ? 7 : req.days();
        if (days < 1 || days > 30) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "剧本草稿证据窗口必须在 1-30 天之间");
        }
        ChildRuleReview review = req != null && req.reviewId() != null
                ? requireReview(familyId, req.reviewId())
                : reviews.findLatestByTopic(familyId, topic.id()).orElse(null);
        if (review != null && !review.topicId().equals(topic.id())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则复盘不属于当前主题");
        }
        ChildRuleExperiment experiment = req != null && req.experimentId() != null
                ? requireExperiment(familyId, req.experimentId())
                : experiments.findCurrentByTopic(familyId, topic.id()).orElse(null);
        if (experiment != null && !experiment.topicId().equals(topic.id())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则实验不属于当前主题");
        }
        ChildRulePlaybook current = playbooks.findCurrentByTopic(familyId, topic.id()).orElse(null);
        ChildTopicFacts facts = topicFacts(familyId, topic.id(), days);
        ChildRulePlaybookDraft output = fakeResponseEnabled
                ? fakePlaybookDraft(topic, experiment, current, review, facts)
                : callPlaybookDraftModel(family, topic, experiment, current, review, facts, days);
        return normalizePlaybookDraft(topic, experiment, review, output);
    }

    public ChildEveningReviewDraft draftEveningReview(
            Long familyId,
            Long topicId,
            ChildEveningReviewDraftRequest req) {
        if (!cloudAllowed.getAsBoolean()) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "晚间复盘内容不能为空");
        }
        ChildGrowthTopic topic = requireTopic(familyId, topicId);
        Family family = requireFamily(familyId);
        LocalDate entryDate = req.entryDate() == null ? familyToday(family) : req.entryDate();
        if (entryDate.isAfter(familyToday(family))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "复盘日期不能晚于今天");
        }
        String text = requiredText(req.text(), "晚间复盘内容不能为空", 3000, "晚间复盘内容最多 3000 字");
        ChildRuleExperiment experiment = experiments.findCurrentByTopic(familyId, topic.id()).orElse(null);
        ChildRulePlaybook current = playbooks.findCurrentByTopic(familyId, topic.id()).orElse(null);
        ChildTopicFacts facts = topicFacts(familyId, topic.id(), 7);
        ChildRuleReview latestReview = reviews.findLatestByTopic(familyId, topic.id()).orElse(null);
        ChildEveningReviewDraft output = fakeResponseEnabled
                ? fakeEveningReviewDraft(topic, experiment, current, entryDate, text)
                : callEveningReviewModel(family, topic, experiment, current, latestReview, facts, entryDate, text);
        return normalizeEveningReviewDraft(topic, experiment, current, entryDate, text, output);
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
        if (!cloudAllowed.getAsBoolean()) {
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

    public ChildRuleReview createReview(Long familyId, Long topicId) {
        if (!cloudAllowed.getAsBoolean()) {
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
        return aiWrites.execute(() -> {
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
                    null,
                    null,
                    now,
                    now));
        });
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

    @Transactional
    public List<MemoryCandidate> memoryCandidatesFromPlaybook(Long familyId, Long playbookId) {
        ChildRulePlaybook playbook = requirePlaybook(familyId, playbookId);
        if (!"active".equals(playbook.status())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "只能为当前规则剧本生成记忆候选");
        }
        ChildGrowthTopic topic = requireTopic(familyId, playbook.topicId());
        LocalDate today = familyToday(familyId);
        List<DailyJournal> sourceJournals = entries.findRecentByTopic(familyId, topic.id(), today.minusDays(29), today).stream()
                .map(entry -> journalRepository.findById(entry.journalId()).orElse(null))
                .filter(journal -> journal != null)
                .filter(DailyJournal::aiAllowed)
                .filter(DailyJournal::memoryCandidateAllowed)
                .toList();
        if (sourceJournals.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "没有可进入成长记忆候选的来源记录");
        }
        candidates.deletePendingBySource("child_rule_playbook", playbook.id());
        Instant now = Instant.now(clock);
        LocalDate occurredDate = sourceJournals.stream()
                .map(DailyJournal::journalDate)
                .max(LocalDate::compareTo)
                .orElse(today);
        List<Long> sourceJournalIds = sourceJournals.stream()
                .map(DailyJournal::id)
                .distinct()
                .toList();
        String script = firstOrTitle(playbook.scripts(), firstOrTitle(playbook.actionSteps(), playbook.title()));
        String fallback = firstOrTitle(playbook.fallbackSteps(), "先确认情绪，再重复一次规则。");
        String content = "在“" + topic.title() + "”中，当前可复用做法是：" + script
                + " 抗拒时采用：" + fallback
                + " 成功信号：" + playbook.successSignal();
        String reason = playbook.evidenceSummary() == null
                ? "基于当前规则剧本和近期小小少年记录，建议人工确认后沉淀为成长记忆。"
                : "基于当前规则剧本证据摘要：" + playbook.evidenceSummary();
        MemoryCandidate candidate = new MemoryCandidate(
                null,
                familyId,
                null,
                "child_rule_playbook",
                playbook.id(),
                occurredDate,
                sourceJournalIds,
                "规则剧本沉淀：" + playbook.title(),
                limit(content, SUMMARY_MAX_LENGTH),
                limit(reason, SUMMARY_MAX_LENGTH),
                highestSensitivity(sourceJournals),
                "pending",
                now,
                now);
        return List.of(candidates.save(candidate));
    }

    public ChildWeeklyRuleReviewDraft draftWeeklyReview(
            Long familyId,
            Long topicId,
            ChildWeeklyRuleReviewDraftRequest req) {
        if (!cloudAllowed.getAsBoolean()) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        ChildGrowthTopic topic = requireTopic(familyId, topicId);
        Family family = requireFamily(familyId);
        LocalDate weekStart = requireCompletedWeekStart(family, req == null ? null : req.weekStart());
        WeeklyEvidence evidence = weeklyEvidence(familyId, topic, family, weekStart);
        ChildWeeklyRuleReviewDraft output = fakeResponseEnabled
                ? fakeWeeklyReviewDraft(topic, evidence)
                : callWeeklyReviewModel(family, topic, evidence);
        return normalizeWeeklyDraft(topic, evidence, output);
    }

    public List<ChildWeeklyRuleReview> listWeeklyReviews(Long familyId, Long topicId, Integer limit) {
        requireTopic(familyId, topicId);
        int normalizedLimit = limit == null ? 8 : limit;
        if (normalizedLimit < 1 || normalizedLimit > 24) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "每周复盘历史数量必须在 1-24 之间");
        }
        return weeklyReviews.findRecentByTopic(familyId, topicId, normalizedLimit);
    }

    public ChildWeeklyRuleReview weeklyReview(Long familyId, Long topicId, LocalDate weekStart) {
        requireTopic(familyId, topicId);
        if (weekStart == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "周起始日期不能为空");
        }
        return weeklyReviews.findByTopicAndWeekStart(familyId, topicId, weekStart)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "本周复盘不存在"));
    }

    @Transactional
    public ChildWeeklyRuleReview createWeeklyReview(
            Long familyId,
            Long topicId,
            ChildWeeklyRuleReviewRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "每周复盘不能为空");
        }
        ChildGrowthTopic topic = requireTopic(familyId, topicId);
        Family family = requireFamily(familyId);
        LocalDate weekStart = requireCompletedWeekStart(family, req.weekStart());
        if (weeklyReviews.findByTopicAndWeekStart(familyId, topic.id(), weekStart).isPresent()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这周已经保存过复盘结论");
        }
        WeeklyEvidence evidence = weeklyEvidence(familyId, topic, family, weekStart);
        ChildRulePlaybook currentPlaybook = playbooks.findCurrentByTopic(familyId, topic.id()).orElse(null);
        ChildRuleExperiment experiment = experiments.findCurrentByTopic(familyId, topic.id()).orElse(null);
        Instant now = Instant.now(clock);
        return weeklyReviews.insert(new ChildWeeklyRuleReview(
                null,
                familyId,
                topic.id(),
                currentPlaybook == null ? null : currentPlaybook.id(),
                currentPlaybook == null ? null : currentPlaybook.version(),
                experiment == null ? null : experiment.id(),
                experiment == null ? null : experiment.updatedAt(),
                weekStart,
                weekStart.plusDays(6),
                evidence.entries().stream().map(ChildGrowthEntry::id).toList(),
                evidence.reviews().stream().map(ChildRuleReview::id).toList(),
                evidence.feedbackTasks().stream().map(FamilyTask::id).toList(),
                evidence.coverage(),
                requiredText(req.summary(), "每周总结不能为空", SUMMARY_MAX_LENGTH, "每周总结最多 2000 字"),
                textList(req.observedPatterns(), LIST_ITEM_MAX_LENGTH),
                textList(req.whatWorked(), LIST_ITEM_MAX_LENGTH),
                textList(req.stuckPoints(), LIST_ITEM_MAX_LENGTH),
                textList(req.possibleReasons(), LIST_ITEM_MAX_LENGTH),
                normalizeEnum(req.decision(), DECISIONS, "continue", "每周复盘决策无效"),
                optionalText(req.decisionReason(), DETAIL_MAX_LENGTH, "决策原因最多 1000 字"),
                requiredText(req.nextWeekFocus(), "下周焦点不能为空", DETAIL_MAX_LENGTH, "下周焦点最多 1000 字"),
                requiredText(req.nextActionTitle(), "下周行动不能为空", RULE_MAX_LENGTH, "下周行动最多 120 字"),
                requiredTextList(req.nextActionSteps(), "下周至少需要一个行动步骤"),
                req.playbookUpdateDraft() == null
                        ? null
                        : normalizePlaybookUpdateDraft(topic, experiment, currentPlaybook, req.playbookUpdateDraft()),
                req.experimentUpdateDraft() == null
                        ? null
                        : normalizeWeeklyExperimentDraft(experiment, req.experimentUpdateDraft()),
                null,
                now,
                now));
    }

    public TaskDraft taskDraftFromWeeklyReview(Long familyId, Long weeklyReviewId) {
        ChildWeeklyRuleReview review = requireWeeklyReview(familyId, weeklyReviewId);
        if (review.taskId() != null
                || tasks.findByFamilyIdAndSource(familyId, "child_weekly_rule_review", weeklyReviewId).isPresent()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这次每周复盘已转为任务");
        }
        LocalDate dueDate = review.weekEnd().plusDays(1);
        LocalDate today = familyToday(familyId);
        if (dueDate.isBefore(today)) {
            dueDate = today;
        }
        return new TaskDraft(
                review.nextActionTitle(),
                "来自小小少年每周复盘：\n" + review.summary() + "\n\n下周焦点：" + review.nextWeekFocus()
                        + "\n\n步骤：\n" + numbered(review.nextActionSteps())
                        + "\n\n决策：" + decisionLabel(review.decision())
                        + (review.decisionReason() == null ? "" : " - " + review.decisionReason()),
                dueDate,
                null,
                null,
                "normal",
                "child_weekly_rule_review",
                review.id(),
                1.0,
                null);
    }

    @Transactional
    public List<MemoryCandidate> memoryCandidatesFromWeeklyReview(Long familyId, Long weeklyReviewId) {
        ChildWeeklyRuleReview review = requireWeeklyReview(familyId, weeklyReviewId);
        if (!"stabilize".equals(review.decision())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "只有稳定沉淀的周度结论可以创建成长记忆候选");
        }
        ChildGrowthTopic topic = requireTopic(familyId, review.topicId());
        List<DailyJournal> sourceJournals = review.sourceEntryIds().stream()
                .map(entryId -> entries.findByIdAndFamilyId(entryId, familyId).orElse(null))
                .filter(entry -> entry != null)
                .map(ChildGrowthEntry::journalId)
                .map(journalId -> journalRepository.findById(journalId).orElse(null))
                .filter(journal -> journal != null)
                .filter(DailyJournal::aiAllowed)
                .filter(DailyJournal::memoryCandidateAllowed)
                .toList();
        if (sourceJournals.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "没有可进入成长记忆候选的来源记录");
        }
        candidates.deletePendingBySource("child_weekly_rule_review", review.id());
        Instant now = Instant.now(clock);
        MemoryCandidate candidate = new MemoryCandidate(
                null,
                familyId,
                null,
                "child_weekly_rule_review",
                review.id(),
                review.weekEnd(),
                sourceJournals.stream().map(DailyJournal::id).distinct().toList(),
                "规则周度沉淀：" + topic.title(),
                limit(review.summary() + " 有效做法：" + String.join("；", review.whatWorked()), SUMMARY_MAX_LENGTH),
                "基于 " + review.weekStart() + " 至 " + review.weekEnd() + " 的规则复盘，建议人工确认后沉淀为成长记忆。",
                highestSensitivity(sourceJournals),
                "pending",
                now,
                now);
        return List.of(candidates.save(candidate));
    }

    public ChildHomeInsight homeInsight(Long familyId) {
        LocalDate today = familyToday(familyId);
        LocalDate latestCompleteWeekStart = today.with(java.time.DayOfWeek.MONDAY).minusWeeks(1);
        List<ChildGrowthTopic> activeTopics = topics.findByFamilyId(familyId, "active");
        List<ChildGrowthTopic> dueTopics = activeTopics.stream()
                .filter(topic -> weeklyReviews.findByTopicAndWeekStart(familyId, topic.id(), latestCompleteWeekStart).isEmpty())
                .toList();
        if (!dueTopics.isEmpty()) {
            ChildGrowthTopic topic = dueTopics.getFirst();
            ChildRuleReview latestReview = reviews.findLatestByTopic(familyId, topic.id()).orElse(null);
            ChildRuleExperiment experiment = experiments.findCurrentByTopic(familyId, topic.id()).orElse(null);
            int count = entries.countRecentByTopic(familyId, topic.id(), today.minusDays(6), today);
            return new ChildHomeInsight(
                    topic,
                    experiment,
                    latestReview,
                    count,
                    "上周的“" + topic.title() + "”还没有完成复盘，先收束有效做法和下周一个行动。",
                    true,
                    latestCompleteWeekStart,
                    dueTopics.size());
        }
        ChildRuleReview latestReview = reviews.findLatestByFamily(familyId).orElse(null);
        if (latestReview != null) {
            ChildGrowthTopic topic = topics.findByIdAndFamilyId(latestReview.topicId(), familyId).orElse(null);
            ChildRuleExperiment experiment = topic == null ? null : experiments.findCurrentByTopic(familyId, topic.id()).orElse(null);
            ChildRulePlaybook playbook = topic == null ? null : playbooks.findCurrentByTopic(familyId, topic.id()).orElse(null);
            int count = topic == null
                    ? 0
                    : entries.countRecentByTopic(familyId, topic.id(), today.minusDays(6), today);
            String prompt = playbook != null
                    ? "当前剧本：" + playbook.title() + "。今晚只做：" + firstOrTitle(playbook.actionSteps(), playbook.title())
                    : experiment == null
                    ? "明天建议只坚持一个规则：" + latestReview.tomorrowActionTitle()
                    : "当前实验：" + experiment.title() + "。今日只做一个行动：" + latestReview.tomorrowActionTitle();
            return new ChildHomeInsight(
                    topic,
                    experiment,
                    latestReview,
                    count,
                    prompt,
                    false,
                    null,
                    0);
        }
        ChildGrowthTopic topic = activeTopics.stream().findFirst().orElse(null);
        if (topic == null) {
            return new ChildHomeInsight(
                    null,
                    null,
                    null,
                    0,
                    "先建立一个规则主题，例如玩具收纳或睡前规则。",
                    false,
                    null,
                    0);
        }
        ChildRuleExperiment experiment = experiments.findCurrentByTopic(familyId, topic.id()).orElse(null);
        ChildRulePlaybook playbook = playbooks.findCurrentByTopic(familyId, topic.id()).orElse(null);
        int count = entries.countRecentByTopic(familyId, topic.id(), today.minusDays(6), today);
        String prompt = playbook != null
                ? "当前剧本：" + playbook.title() + "。今晚只做：" + firstOrTitle(playbook.actionSteps(), playbook.title())
                : experiment != null
                ? "当前实验：" + experiment.title() + "。晚上复盘今天是否有效。"
                : count == 0 ? "记录一次规则事件，晚上再复盘。" : "已有记录，可以生成一次规则复盘。";
        return new ChildHomeInsight(
                topic,
                experiment,
                null,
                count,
                prompt,
                false,
                null,
                0);
    }

    private WeeklyEvidence weeklyEvidence(
            Long familyId,
            ChildGrowthTopic topic,
            Family family,
            LocalDate weekStart) {
        LocalDate weekEnd = weekStart.plusDays(6);
        List<ChildGrowthEntry> allEntries = entries.findByFamilyId(familyId, topic.id(), weekStart, weekEnd);
        List<ChildGrowthEntry> eligibleEntries = allEntries.stream()
                .filter(entry -> journalRepository.findById(entry.journalId())
                        .map(DailyJournal::aiAllowed)
                        .orElse(false))
                .toList();
        List<ChildRuleReview> dailyReviews = reviews.findRecentByTopic(familyId, topic.id(), weekStart, weekEnd);
        ZoneId familyZone = familyZone(family);
        List<FamilyTask> feedbackTasks = tasks.findChildRuleFeedbackByTopicWithin(
                familyId,
                topic.id(),
                weekStart.atStartOfDay(familyZone).toInstant(),
                weekEnd.plusDays(1).atStartOfDay(familyZone).toInstant());
        List<String> missing = new java.util.ArrayList<>();
        if (eligibleEntries.size() < 3) {
            missing.add("至少再记录 " + (3 - eligibleEntries.size()) + " 次真实规则事件");
        }
        if (feedbackTasks.isEmpty()) {
            missing.add("至少补一条任务执行反馈");
        }
        ChildWeeklyEvidenceCoverage coverage = new ChildWeeklyEvidenceCoverage(
                eligibleEntries.size(),
                feedbackTasks.size(),
                dailyReviews.size(),
                allEntries.size() - eligibleEntries.size(),
                List.copyOf(missing));
        return new WeeklyEvidence(
                weekStart,
                weekEnd,
                eligibleEntries,
                dailyReviews,
                feedbackTasks,
                experiments.findCurrentByTopic(familyId, topic.id()).orElse(null),
                playbooks.findCurrentByTopic(familyId, topic.id()).orElse(null),
                coverage);
    }

    private LocalDate requireCompletedWeekStart(Family family, LocalDate requested) {
        LocalDate today = familyToday(family);
        LocalDate weekStart = requested == null
                ? today.with(java.time.DayOfWeek.MONDAY).minusWeeks(1)
                : requested;
        if (weekStart.getDayOfWeek() != java.time.DayOfWeek.MONDAY) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "每周复盘必须从周一开始");
        }
        if (weekStart.plusDays(6).isAfter(today)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "只能复盘已结束的完整自然周");
        }
        return weekStart;
    }

    private ZoneId familyZone(Family family) {
        try {
            return ZoneId.of(family.timezone());
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效");
        }
    }

    private ChildWeeklyRuleReviewDraft callWeeklyReviewModel(
            Family family,
            ChildGrowthTopic topic,
            WeeklyEvidence evidence) {
        if (!providerConfigured) {
            throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                    "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        }
        BeanOutputConverter<ChildWeeklyRuleReviewDraft> converter =
                new BeanOutputConverter<>(ChildWeeklyRuleReviewDraft.class);
        String prompt = promptLoader.childWeeklyRuleReview()
                .replace("{context}", weeklyReviewContext(family, topic, evidence))
                .replace("{outputSchema}", converter.getFormat());
        String raw;
        try {
            raw = aiGateway.call("child-coaching", prompt, modelCaller);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_CALL_FAILED, "调用模型失败: " + e.getMessage());
        }
        try {
            ChildWeeklyRuleReviewDraft output = converter.convert(extractJson(raw));
            if (output == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回每周复盘为空");
            }
            return output;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析每周复盘失败: " + e.getMessage());
        }
    }

    private String weeklyReviewContext(Family family, ChildGrowthTopic topic, WeeklyEvidence evidence) {
        StringBuilder sb = new StringBuilder();
        sb.append("# family\nname: ").append(family.name()).append("\ntimezone: ").append(family.timezone()).append("\n");
        sb.append("\n# ruleTopic\nid: ").append(topic.id()).append("\ntitle: ").append(topic.title()).append("\n");
        sb.append("\n# period\nstart: ").append(evidence.weekStart()).append("\nend: ").append(evidence.weekEnd()).append("\n");
        sb.append("\n# evidenceCoverage\nentries: ").append(evidence.coverage().entryCount())
                .append("\ntaskFeedback: ").append(evidence.coverage().taskFeedbackCount())
                .append("\ndailyReviews: ").append(evidence.coverage().dailyReviewCount())
                .append("\nexcludedPrivateEntries: ").append(evidence.coverage().excludedPrivateEntryCount())
                .append("\nmissingEvidence: ").append(String.join(" / ", evidence.coverage().missingEvidence())).append("\n");
        sb.append("\n# currentExperiment\n");
        if (evidence.experiment() == null) {
            sb.append("none\n");
        } else {
            sb.append("title: ").append(evidence.experiment().title())
                    .append("\nhypothesis: ").append(evidence.experiment().hypothesis())
                    .append("\nstrategySteps: ").append(String.join(" / ", evidence.experiment().strategySteps()))
                    .append("\nsuccessSignal: ").append(evidence.experiment().successSignal()).append("\n");
        }
        sb.append("\n# currentPlaybook\n");
        if (evidence.playbook() == null) {
            sb.append("none\n");
        } else {
            sb.append("title: ").append(evidence.playbook().title())
                    .append("\nactionSteps: ").append(String.join(" / ", evidence.playbook().actionSteps()))
                    .append("\nscripts: ").append(String.join(" / ", evidence.playbook().scripts()))
                    .append("\nfallbackSteps: ").append(String.join(" / ", evidence.playbook().fallbackSteps()))
                    .append("\nsuccessSignal: ").append(evidence.playbook().successSignal()).append("\n");
        }
        sb.append("\n# weeklyEntries\n");
        for (ChildGrowthEntry entry : evidence.entries()) {
            sb.append("- date ").append(entry.entryDate())
                    .append(" scene ").append(value(entry.scene()))
                    .append(" reaction ").append(value(entry.childReaction()))
                    .append(" response ").append(value(entry.parentResponse()))
                    .append(" outcome ").append(value(entry.outcome())).append("\n");
        }
        sb.append("\n# dailyReviews\n");
        for (ChildRuleReview review : evidence.reviews()) {
            sb.append("- ").append(review.reviewDate()).append(" decision ").append(value(review.decision()))
                    .append(" summary ").append(limit(review.summary(), LIST_ITEM_MAX_LENGTH)).append("\n");
        }
        sb.append("\n# taskFeedback\n");
        for (FamilyTask task : evidence.feedbackTasks()) {
            sb.append("- ").append(task.status()).append(" score ").append(task.feedbackScore())
                    .append(" note ").append(value(task.feedbackNote())).append("\n");
        }
        return sb.toString();
    }

    private ChildWeeklyRuleReviewDraft fakeWeeklyReviewDraft(ChildGrowthTopic topic, WeeklyEvidence evidence) {
        boolean evidenceEnough = evidence.coverage().missingEvidence().isEmpty();
        String response = evidence.entries().stream()
                .map(ChildGrowthEntry::parentResponse)
                .filter(value -> value != null && !value.isBlank())
                .findFirst()
                .orElse("提前预告并给出一个可接受选择");
        String stuck = evidence.entries().stream()
                .map(ChildGrowthEntry::childReaction)
                .filter(value -> value != null && !value.isBlank())
                .findFirst()
                .orElse("还需要更多真实记录");
        String decision = evidenceEnough ? "continue" : "continue";
        String focus = evidenceEnough
                ? "继续观察“" + response + "”在不同场景下是否稳定有效。"
                : "先补足同一规则的真实记录，再决定是否调整。";
        return new ChildWeeklyRuleReviewDraft(
                evidence.weekStart(),
                evidence.weekEnd(),
                evidence.coverage(),
                "本周围绕“" + topic.title() + "”收集到 " + evidence.entries().size() + " 条允许 AI 分析的记录。",
                List.of("记录集中在同一个规则主题，先看重复场景与处理方式。"),
                evidence.entries().isEmpty() ? List.of() : List.of(response + " 在部分记录中带来更平稳的结果。"),
                evidence.entries().isEmpty() ? List.of("尚无足够记录。") : List.of(stuck),
                List.of("孩子对规则切换的接受度，可能与预告和选择感有关。"),
                decision,
                evidenceEnough ? "现有做法值得再观察一周。" : "证据不足，先继续观察。",
                focus,
                "下周先坚持一次：" + response,
                List.of("在触发场景前简短预告", "给出一个可接受选择", "记录孩子反应和结果"),
                null,
                null,
                evidenceEnough ? 0.78 : 0.45,
                evidence.coverage().missingEvidence());
    }

    private ChildWeeklyRuleReviewDraft normalizeWeeklyDraft(
            ChildGrowthTopic topic,
            WeeklyEvidence evidence,
            ChildWeeklyRuleReviewDraft output) {
        if (output == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回每周复盘为空");
        }
        ChildRulePlaybookRequest playbookDraft = output.playbookUpdateDraft() == null
                ? null
                : normalizePlaybookUpdateDraft(topic, evidence.experiment(), evidence.playbook(), output.playbookUpdateDraft());
        return new ChildWeeklyRuleReviewDraft(
                evidence.weekStart(),
                evidence.weekEnd(),
                evidence.coverage(),
                requiredModelText(output.summary(), "模型返回缺少每周总结", SUMMARY_MAX_LENGTH),
                textList(output.observedPatterns(), LIST_ITEM_MAX_LENGTH),
                textList(output.whatWorked(), LIST_ITEM_MAX_LENGTH),
                textList(output.stuckPoints(), LIST_ITEM_MAX_LENGTH),
                textList(output.possibleReasons(), LIST_ITEM_MAX_LENGTH),
                normalizeEnum(output.decision(), DECISIONS, "continue", "每周复盘决策无效"),
                modelText(output.decisionReason(), DETAIL_MAX_LENGTH),
                requiredModelText(output.nextWeekFocus(), "模型返回缺少下周焦点", DETAIL_MAX_LENGTH),
                requiredModelText(output.nextActionTitle(), "模型返回缺少下周行动", RULE_MAX_LENGTH),
                requiredTextList(output.nextActionSteps(), "模型返回缺少下周行动步骤"),
                playbookDraft,
                output.experimentUpdateDraft() == null
                        ? null
                        : normalizeWeeklyExperimentDraft(evidence.experiment(), output.experimentUpdateDraft()),
                output.confidence() == null ? 0.6 : Math.max(0, Math.min(1, output.confidence())),
                textList(output.missingEvidence(), LIST_ITEM_MAX_LENGTH));
    }

    private ChildRuleExperimentRequest normalizeWeeklyExperimentDraft(
            ChildRuleExperiment current,
            ChildRuleExperimentRequest draft) {
        if (draft == null) {
            return null;
        }
        return new ChildRuleExperimentRequest(
                requiredModelText(draft.title() == null && current != null ? current.title() : draft.title(),
                        "模型返回缺少实验标题", RULE_MAX_LENGTH),
                requiredModelText(draft.hypothesis() == null && current != null ? current.hypothesis() : draft.hypothesis(),
                        "模型返回缺少实验假设", DETAIL_MAX_LENGTH),
                draft.strategySteps() == null && current != null
                        ? current.strategySteps()
                        : requiredTextList(draft.strategySteps(), "模型返回缺少实验做法"),
                requiredModelText(draft.successSignal() == null && current != null
                                ? current.successSignal()
                                : draft.successSignal(),
                        "模型返回缺少成功信号", DETAIL_MAX_LENGTH),
                draft.startDate() == null && current != null ? current.startDate() : draft.startDate(),
                draft.endDate() == null && current != null ? current.endDate() : draft.endDate(),
                draft.createdFromReviewId() == null && current != null
                        ? current.createdFromReviewId()
                        : draft.createdFromReviewId());
    }

    private ChildWeeklyRuleReview requireWeeklyReview(Long familyId, Long weeklyReviewId) {
        if (weeklyReviewId == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "每周复盘不能为空");
        }
        return weeklyReviews.findByIdAndFamilyId(weeklyReviewId, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "每周复盘不存在"));
    }

    private record WeeklyEvidence(
            LocalDate weekStart,
            LocalDate weekEnd,
            List<ChildGrowthEntry> entries,
            List<ChildRuleReview> reviews,
            List<FamilyTask> feedbackTasks,
            ChildRuleExperiment experiment,
            ChildRulePlaybook playbook,
            ChildWeeklyEvidenceCoverage coverage) {}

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
            raw = aiGateway.call("child-coaching", prompt, modelCaller);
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
            raw = aiGateway.call("child-coaching", prompt, modelCaller);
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

    private ChildRulePlaybookDraft callPlaybookDraftModel(
            Family family,
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            ChildRulePlaybook current,
            ChildRuleReview review,
            ChildTopicFacts facts,
            int days) {
        if (!providerConfigured) {
            throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                    "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        }
        BeanOutputConverter<ChildRulePlaybookDraft> converter = new BeanOutputConverter<>(ChildRulePlaybookDraft.class);
        String prompt = promptLoader.childRulePlaybook()
                .replace("{context}", playbookDraftContext(family, topic, experiment, current, review, facts, days))
                .replace("{outputSchema}", converter.getFormat());
        String raw;
        try {
            raw = aiGateway.call("child-coaching", prompt, modelCaller);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_CALL_FAILED, "调用模型失败: " + e.getMessage());
        }
        try {
            ChildRulePlaybookDraft output = converter.convert(extractJson(raw));
            if (output == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回规则剧本草稿为空");
            }
            return output;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析规则剧本草稿失败: " + e.getMessage());
        }
    }

    private String playbookDraftContext(
            Family family,
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            ChildRulePlaybook current,
            ChildRuleReview review,
            ChildTopicFacts facts,
            int days) {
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
                .append("id: ").append(topic.id()).append("\n")
                .append("title: ").append(topic.title()).append("\n")
                .append("description: ").append(value(topic.description())).append("\n");
        sb.append("\n# currentExperiment\n");
        if (experiment == null) {
            sb.append("none\n");
        } else {
            sb.append("id: ").append(experiment.id()).append("\n")
                    .append("title: ").append(experiment.title()).append("\n")
                    .append("hypothesis: ").append(experiment.hypothesis()).append("\n")
                    .append("strategySteps: ").append(String.join(" / ", experiment.strategySteps())).append("\n")
                    .append("successSignal: ").append(experiment.successSignal()).append("\n");
        }
        sb.append("\n# currentPlaybook\n");
        if (current == null) {
            sb.append("none\n");
        } else {
            sb.append("id: ").append(current.id()).append("\n")
                    .append("version: ").append(current.version()).append("\n")
                    .append("title: ").append(current.title()).append("\n")
                    .append("goal: ").append(current.goal()).append("\n")
                    .append("scenario: ").append(value(current.scenario())).append("\n")
                    .append("actionSteps: ").append(String.join(" / ", current.actionSteps())).append("\n")
                    .append("scripts: ").append(String.join(" / ", current.scripts())).append("\n")
                    .append("avoidances: ").append(String.join(" / ", current.avoidances())).append("\n")
                    .append("fallbackSteps: ").append(String.join(" / ", current.fallbackSteps())).append("\n")
                    .append("successSignal: ").append(current.successSignal()).append("\n")
                    .append("evidenceSummary: ").append(value(current.evidenceSummary())).append("\n");
        }
        sb.append("\n# review\n");
        if (review == null) {
            sb.append("none\n");
        } else {
            sb.append("id: ").append(review.id()).append("\n")
                    .append("date: ").append(review.reviewDate()).append("\n")
                    .append("summary: ").append(review.summary()).append("\n")
                    .append("decision: ").append(value(review.decision())).append("\n")
                    .append("decisionReason: ").append(value(review.decisionReason())).append("\n")
                    .append("whatWorked: ").append(String.join(" / ", review.whatWorked())).append("\n")
                    .append("whatToAdjust: ").append(String.join(" / ", review.whatToAdjust())).append("\n");
        }
        sb.append("\n# evidenceWindow\n")
                .append("days: ").append(days).append("\n")
                .append("patterns: ").append(String.join(" / ", facts.patterns())).append("\n")
                .append("workedResponses: ").append(String.join(" / ", facts.workedResponses())).append("\n")
                .append("stuckPoints: ").append(String.join(" / ", facts.stuckPoints())).append("\n");
        sb.append("\n# recentEntries\n");
        for (ChildGrowthEntry entry : facts.recentEntries()) {
            sb.append("- entryId ").append(entry.id())
                    .append(" date ").append(entry.entryDate())
                    .append(" scene ").append(value(entry.scene()))
                    .append(" reaction ").append(value(entry.childReaction()))
                    .append(" response ").append(value(entry.parentResponse()))
                    .append(" outcome ").append(value(entry.outcome()))
                    .append("\n");
        }
        sb.append("\n# taskFeedback\n");
        for (FamilyTask task : facts.taskFeedback()) {
            sb.append("- taskId ").append(task.id())
                    .append(" status ").append(task.status())
                    .append(" score ").append(task.feedbackScore())
                    .append(" note ").append(value(task.feedbackNote()))
                    .append("\n");
        }
        return sb.toString();
    }

    private ChildEveningReviewDraft callEveningReviewModel(
            Family family,
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            ChildRulePlaybook current,
            ChildRuleReview latestReview,
            ChildTopicFacts facts,
            LocalDate entryDate,
            String text) {
        if (!providerConfigured) {
            throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                    "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        }
        BeanOutputConverter<ChildEveningReviewDraft> converter = new BeanOutputConverter<>(ChildEveningReviewDraft.class);
        String prompt = promptLoader.childEveningReview()
                .replace("{context}", eveningReviewContext(
                        family,
                        topic,
                        experiment,
                        current,
                        latestReview,
                        facts,
                        entryDate,
                        text))
                .replace("{outputSchema}", converter.getFormat());
        String raw;
        try {
            raw = aiGateway.call("child-coaching", prompt, modelCaller);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_CALL_FAILED, "调用模型失败: " + e.getMessage());
        }
        try {
            ChildEveningReviewDraft output = converter.convert(extractJson(raw));
            if (output == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回晚间复盘草稿为空");
            }
            return output;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析晚间复盘草稿失败: " + e.getMessage());
        }
    }

    private String eveningReviewContext(
            Family family,
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            ChildRulePlaybook current,
            ChildRuleReview latestReview,
            ChildTopicFacts facts,
            LocalDate entryDate,
            String text) {
        return playbookDraftContext(family, topic, experiment, current, latestReview, facts, 7)
                + "\n# eveningReviewInput\n"
                + "entryDate: " + entryDate + "\n"
                + "rawText: " + text + "\n";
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

    private static ChildRulePlaybookDraft fakePlaybookDraft(
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            ChildRulePlaybook current,
            ChildRuleReview review,
            ChildTopicFacts facts) {
        boolean hasEvidence = !facts.recentEntries().isEmpty() || review != null || !facts.taskFeedback().isEmpty();
        String title = current == null ? topic.title() + "规则剧本" : current.title();
        String goal = experiment == null
                ? "让孩子在“" + topic.title() + "”中更清楚接下来会发生什么。"
                : experiment.hypothesis();
        List<String> actionSteps = experiment == null
                ? List.of("提前预告规则即将开始。", "给出两个都可接受的选择。", "完成后立即兑现后续安排。")
                : experiment.strategySteps();
        String script = "读完这一步我们就开始" + topic.title() + "。你可以自己来，或者爸爸帮你。";
        ChildRulePlaybookRequest draft = new ChildRulePlaybookRequest(
                experiment == null ? null : experiment.id(),
                title,
                goal,
                "规则切换前 5-10 分钟，孩子还沉浸在当前活动时。",
                actionSteps,
                List.of(script),
                List.of("临时增加新条件。", "在哭闹中反复讲道理。"),
                List.of("先确认情绪。", "只重复一次规则和两个选择。", "如果仍抗拒，缩短流程但不增加额外奖励。"),
                experiment == null ? "孩子能在一次提醒后开始配合。" : experiment.successSignal(),
                hasEvidence ? "基于近期记录、任务反馈和复盘，孩子对可预期顺序与少量选择反应更好。" : null,
                review == null ? null : review.id());
        return new ChildRulePlaybookDraft(
                draft,
                new ChildTonightAction(
                        "今晚只做一次提前预告",
                        "规则开始前 5-10 分钟",
                        script,
                        "如果哭闹，先共情，再只给两个选择，不增加第三个选项。"),
                hasEvidence ? 0.76 : 0.42,
                hasEvidence ? List.of() : List.of("至少补充一条真实规则事件记录", "最好完成一次晚间复盘"));
    }

    private static ChildEveningReviewDraft fakeEveningReviewDraft(
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            ChildRulePlaybook current,
            LocalDate entryDate,
            String text) {
        ChildEntryDraftOutput entryOutput = fakeEntryDraftOutput(topic, text);
        ChildEntryDraft entryDraft = new ChildEntryDraft(
                new ChildGrowthEntryRequest(
                        topic.id(),
                        entryDate,
                        text,
                        entryOutput.ruleName() == null ? topic.title() : entryOutput.ruleName(),
                        entryOutput.scene(),
                        entryOutput.childReaction(),
                        entryOutput.parentResponse(),
                        entryOutput.outcome(),
                        entryOutput.nextObservation(),
                        entryOutput.intensity(),
                        true,
                        true,
                        "normal"),
                entryOutput.confidence(),
                entryOutput.missingFields());
        ChildRulePlaybookRequest playbookUpdate = null;
        if (current != null) {
            playbookUpdate = new ChildRulePlaybookRequest(
                    current.experimentId(),
                    current.title(),
                    current.goal(),
                    current.scenario(),
                    current.actionSteps(),
                    current.scripts(),
                    current.avoidances(),
                    current.fallbackSteps(),
                    current.successSignal(),
                    "晚间复盘补充：" + limit(text, 160),
                    current.createdFromReviewId());
        } else if (experiment != null) {
            playbookUpdate = fakePlaybookDraft(topic, experiment, null, null,
                    new ChildTopicFacts(topic, experiment, List.of(), List.of(), List.of(), List.of(), List.of()))
                    .draft();
        }
        String decision = text.contains("暂停") ? "pause" : text.contains("调整") ? "adjust" : "continue";
        return new ChildEveningReviewDraft(
                entryDraft,
                playbookUpdate,
                decision,
                "今晚只记录一个信号：这个做法是让切换更容易，还是更难？");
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

    private ChildRulePlaybookDraft normalizePlaybookDraft(
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            ChildRuleReview review,
            ChildRulePlaybookDraft output) {
        if (output == null || output.draft() == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回缺少规则剧本草稿");
        }
        ChildRulePlaybookRequest draft = output.draft();
        Long experimentId = draft.experimentId();
        if (experimentId != null) {
            validateExperimentForTopic(topic.familyId(), experimentId, topic.id());
        } else if (experiment != null) {
            experimentId = experiment.id();
        }
        Long reviewId = draft.createdFromReviewId();
        if (reviewId != null) {
            validateReviewForTopic(topic.familyId(), reviewId, topic.id());
        } else if (review != null) {
            reviewId = review.id();
        }
        ChildTonightAction action = output.tonightAction();
        if (action == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回缺少今晚行动");
        }
        double confidence = output.confidence() == null ? 0.6 : Math.max(0, Math.min(1, output.confidence()));
        return new ChildRulePlaybookDraft(
                new ChildRulePlaybookRequest(
                        experimentId,
                        requiredModelText(draft.title(), "模型返回缺少剧本标题", RULE_MAX_LENGTH),
                        requiredModelText(draft.goal(), "模型返回缺少剧本目标", DETAIL_MAX_LENGTH),
                        modelText(draft.scenario(), DETAIL_MAX_LENGTH),
                        requiredPlaybookList(draft.actionSteps(), "模型返回缺少行动步骤"),
                        playbookList(draft.scripts()),
                        playbookList(draft.avoidances()),
                        requiredPlaybookList(draft.fallbackSteps(), "模型返回缺少 fallback"),
                        requiredModelText(draft.successSignal(), "模型返回缺少成功信号", DETAIL_MAX_LENGTH),
                        modelText(draft.evidenceSummary(), SUMMARY_MAX_LENGTH),
                        reviewId),
                new ChildTonightAction(
                        requiredModelText(action.title(), "模型返回缺少今晚行动标题", RULE_MAX_LENGTH),
                        modelText(action.trigger(), LIST_ITEM_MAX_LENGTH),
                        modelText(action.script(), LIST_ITEM_MAX_LENGTH),
                        modelText(action.fallback(), LIST_ITEM_MAX_LENGTH)),
                confidence,
                textList(output.missingEvidence(), LIST_ITEM_MAX_LENGTH));
    }

    private ChildEveningReviewDraft normalizeEveningReviewDraft(
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            ChildRulePlaybook current,
            LocalDate entryDate,
            String rawText,
            ChildEveningReviewDraft output) {
        if (output == null || output.entryDraft() == null || output.entryDraft().draft() == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回缺少记录草稿");
        }
        ChildGrowthEntryRequest entry = output.entryDraft().draft();
        String intensity = entry.intensity() == null || entry.intensity().isBlank()
                ? "medium"
                : validateEnum(entry.intensity(), INTENSITIES, "强度无效");
        double confidence = Math.max(0, Math.min(1, output.entryDraft().confidence()));
        ChildEntryDraft normalizedEntry = new ChildEntryDraft(
                new ChildGrowthEntryRequest(
                        topic.id(),
                        entryDate,
                        requiredModelText(entry.content() == null ? rawText : entry.content(),
                                "模型返回缺少记录内容", 5000),
                        requiredModelText(entry.ruleName() == null ? topic.title() : entry.ruleName(),
                                "模型返回缺少规则名称", RULE_MAX_LENGTH),
                        modelText(entry.scene(), DETAIL_MAX_LENGTH),
                        modelText(entry.childReaction(), DETAIL_MAX_LENGTH),
                        modelText(entry.parentResponse(), DETAIL_MAX_LENGTH),
                        modelText(entry.outcome(), DETAIL_MAX_LENGTH),
                        modelText(entry.nextObservation(), DETAIL_MAX_LENGTH),
                        intensity,
                        entry.aiAllowed() == null || entry.aiAllowed(),
                        entry.memoryCandidateAllowed() == null || entry.memoryCandidateAllowed(),
                        normalizeEnum(entry.sensitivityLevel(), SENSITIVITIES, "normal", "敏感等级无效")),
                confidence,
                textList(output.entryDraft().missingFields(), LIST_ITEM_MAX_LENGTH));
        ChildRulePlaybookRequest updateDraft = output.playbookUpdateDraft() == null
                ? null
                : normalizePlaybookUpdateDraft(topic, experiment, current, output.playbookUpdateDraft());
        return new ChildEveningReviewDraft(
                normalizedEntry,
                updateDraft,
                normalizeDecision(output.decisionSuggestion()),
                modelText(output.tonightActionFeedbackPrompt(), LIST_ITEM_MAX_LENGTH));
    }

    private ChildRulePlaybookRequest normalizePlaybookUpdateDraft(
            ChildGrowthTopic topic,
            ChildRuleExperiment experiment,
            ChildRulePlaybook current,
            ChildRulePlaybookRequest draft) {
        Long experimentId = draft.experimentId();
        if (experimentId != null) {
            validateExperimentForTopic(topic.familyId(), experimentId, topic.id());
        } else if (experiment != null) {
            experimentId = experiment.id();
        } else if (current != null) {
            experimentId = current.experimentId();
        }
        Long reviewId = draft.createdFromReviewId();
        if (reviewId != null) {
            validateReviewForTopic(topic.familyId(), reviewId, topic.id());
        } else if (current != null) {
            reviewId = current.createdFromReviewId();
        }
        return new ChildRulePlaybookRequest(
                experimentId,
                requiredModelText(draft.title() == null && current != null ? current.title() : draft.title(),
                        "模型返回缺少剧本标题", RULE_MAX_LENGTH),
                requiredModelText(draft.goal() == null && current != null ? current.goal() : draft.goal(),
                        "模型返回缺少剧本目标", DETAIL_MAX_LENGTH),
                modelText(draft.scenario() == null && current != null ? current.scenario() : draft.scenario(), DETAIL_MAX_LENGTH),
                draft.actionSteps() == null && current != null
                        ? current.actionSteps()
                        : requiredPlaybookList(draft.actionSteps(), "模型返回缺少行动步骤"),
                draft.scripts() == null && current != null ? current.scripts() : playbookList(draft.scripts()),
                draft.avoidances() == null && current != null ? current.avoidances() : playbookList(draft.avoidances()),
                draft.fallbackSteps() == null && current != null
                        ? current.fallbackSteps()
                        : requiredPlaybookList(draft.fallbackSteps(), "模型返回缺少 fallback"),
                requiredModelText(draft.successSignal() == null && current != null
                                ? current.successSignal()
                                : draft.successSignal(),
                        "模型返回缺少成功信号", DETAIL_MAX_LENGTH),
                modelText(draft.evidenceSummary() == null && current != null
                                ? current.evidenceSummary()
                                : draft.evidenceSummary(),
                        SUMMARY_MAX_LENGTH),
                reviewId);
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

    private ChildRulePlaybook requirePlaybook(Long familyId, Long playbookId) {
        if (playbookId == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则剧本不能为空");
        }
        return playbooks.findByIdAndFamilyId(playbookId, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "规则剧本不存在"));
    }

    private ChildRuleExperiment requireExperiment(Long familyId, Long experimentId) {
        return experiments.findByIdAndFamilyId(experimentId, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "规则实验不存在"));
    }

    private Long validateExperimentForTopic(Long familyId, Long experimentId, Long topicId) {
        ChildRuleExperiment experiment = requireExperiment(familyId, experimentId);
        if (!experiment.topicId().equals(topicId)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则实验不属于当前主题");
        }
        return experiment.id();
    }

    private Long validateReviewForTopic(Long familyId, Long reviewId, Long topicId) {
        ChildRuleReview review = requireReview(familyId, reviewId);
        if (!review.topicId().equals(topicId)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则复盘不属于当前主题");
        }
        return review.id();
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

    private static List<String> playbookList(List<String> values) {
        List<String> normalized = textList(values, LIST_ITEM_MAX_LENGTH);
        if (normalized.size() > PLAYBOOK_LIST_MAX_ITEMS) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则剧本列表最多 8 项");
        }
        return normalized;
    }

    private static List<String> requiredPlaybookList(List<String> values, String blankMessage) {
        List<String> normalized = playbookList(values);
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
            case "stabilize" -> "稳定沉淀";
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

    private static String firstOrTitle(List<String> values, String fallback) {
        return values == null || values.isEmpty() ? fallback : values.get(0);
    }

    private static String highestSensitivity(List<DailyJournal> journals) {
        if (journals.stream().anyMatch(journal -> "sensitive".equals(journal.sensitivityLevel()))) {
            return "sensitive";
        }
        if (journals.stream().anyMatch(journal -> "private".equals(journal.sensitivityLevel()))) {
            return "private";
        }
        return "normal";
    }

    private static String value(String value) {
        return value == null || value.isBlank() ? "未记录" : value.trim();
    }
}
