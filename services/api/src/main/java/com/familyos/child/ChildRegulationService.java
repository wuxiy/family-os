package com.familyos.child;

import com.familyos.ai.AiModelGateway;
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
public class ChildRegulationService {
    private static final int DETAIL_MAX_LENGTH = 1000;
    private static final int CONTENT_MAX_LENGTH = 5000;
    private static final int LIST_ITEM_MAX_LENGTH = 240;
    private static final Set<String> INTENSITIES = Set.of("low", "medium", "high");
    private static final Set<String> SENSITIVITIES = Set.of("normal", "private", "sensitive");

    private final ChildRegulationEpisodeRepository episodes;
    private final ChildRegulationReviewRepository reviews;
    private final JournalService journalService;
    private final JournalRepository journals;
    private final TaskRepository tasks;
    private final MemberRepository members;
    private final FamilyRepository families;
    private final PromptLoader promptLoader;
    private final BooleanSupplier cloudAllowed;
    private final boolean fakeResponseEnabled;
    private final boolean providerConfigured;
    private final Function<String, String> modelCaller;
    private final AiModelGateway aiGateway;
    private final Clock clock;

    @Autowired
    public ChildRegulationService(
            ChildRegulationEpisodeRepository episodes,
            ChildRegulationReviewRepository reviews,
            JournalService journalService,
            JournalRepository journals,
            TaskRepository tasks,
            MemberRepository members,
            FamilyRepository families,
            PromptLoader promptLoader,
            CloudPermission cloudPermission,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${familyos.ai.provider-configured:}") String apiKey,
            Clock clock,
            ObjectProvider<ChatClient.Builder> chatClientBuilder,
            AiModelGateway aiGateway) {
        this(episodes, reviews, journalService, journals, tasks, members, families, promptLoader, cloudPermission::isAllowed,
                fakeResponseEnabled, fakeResponseEnabled || (apiKey != null && !apiKey.isBlank()),
                defaultModelCaller(chatClientBuilder), clock, aiGateway);
    }

    ChildRegulationService(
            ChildRegulationEpisodeRepository episodes,
            ChildRegulationReviewRepository reviews,
            JournalService journalService,
            JournalRepository journals,
            TaskRepository tasks,
            MemberRepository members,
            FamilyRepository families,
            PromptLoader promptLoader,
            BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            Clock clock) {
        this(episodes, reviews, journalService, journals, tasks, members, families, promptLoader, cloudAllowed,
                fakeResponseEnabled, providerConfigured, modelCaller, clock, AiModelGateway.direct());
    }

    private ChildRegulationService(
            ChildRegulationEpisodeRepository episodes,
            ChildRegulationReviewRepository reviews,
            JournalService journalService,
            JournalRepository journals,
            TaskRepository tasks,
            MemberRepository members,
            FamilyRepository families,
            PromptLoader promptLoader,
            BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            Clock clock,
            AiModelGateway aiGateway) {
        this.episodes = episodes;
        this.reviews = reviews;
        this.journalService = journalService;
        this.journals = journals;
        this.tasks = tasks;
        this.members = members;
        this.families = families;
        this.promptLoader = promptLoader;
        this.cloudAllowed = cloudAllowed;
        this.fakeResponseEnabled = fakeResponseEnabled;
        this.providerConfigured = providerConfigured;
        this.modelCaller = modelCaller;
        this.aiGateway = aiGateway;
        this.clock = clock;
    }

    @Transactional
    public ChildRegulationEpisode createEpisode(Long familyId, ChildRegulationEpisodeRequest req) {
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "情绪事件不能为空");
        }
        Family family = requireFamily(familyId);
        LocalDate today = familyToday(family);
        Long childMemberId = req.childMemberId() == null ? defaultChildMemberId(familyId) : validateChildMember(familyId, req.childMemberId());
        LocalDate episodeDate = req.episodeDate() == null ? today : req.episodeDate();
        if (episodeDate.isAfter(today)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "事件日期不能晚于今天");
        }
        String content = requiredText(req.content(), "请先记录发生了什么", CONTENT_MAX_LENGTH, "事件记录最多 5000 字");
        String intensity = normalizeEnum(req.intensity(), INTENSITIES, "medium", "情绪强度无效");
        List<String> signals = textList(req.observedSignals(), 6, "观察信号最多 6 项");
        DailyJournal journal = journalService.create(familyId, new JournalRequest(
                episodeDate, null, content, List.of(childMemberId), List.of("育儿", "冲突"), "anxious", true,
                null, null, normalizeEnum(req.sensitivityLevel(), SENSITIVITIES, "normal", "敏感等级无效"),
                req.aiAllowed(), false));
        Instant now = Instant.now(clock);
        return episodes.insert(new ChildRegulationEpisode(
                null, familyId, childMemberId, journal.id(), episodeDate,
                optionalText(req.trigger(), DETAIL_MAX_LENGTH, "触发场景最多 1000 字"), signals,
                optionalText(req.parentFirstResponse(), DETAIL_MAX_LENGTH, "第一反应最多 1000 字"),
                optionalText(req.boundaryUsed(), DETAIL_MAX_LENGTH, "边界表达最多 1000 字"),
                optionalText(req.repairAttempt(), DETAIL_MAX_LENGTH, "修复尝试最多 1000 字"),
                optionalText(req.recoveryOutcome(), DETAIL_MAX_LENGTH, "恢复结果最多 1000 字"), intensity, now, now));
    }

    public List<ChildRegulationEpisode> listEpisodes(Long familyId, Long childMemberId, LocalDate from, LocalDate to) {
        Family family = requireFamily(familyId);
        Long childId = childMemberId == null ? defaultChildMemberId(familyId) : validateChildMember(familyId, childMemberId);
        LocalDate today = familyToday(family);
        LocalDate fromDate = from == null ? today.minusDays(13) : from;
        LocalDate toDate = to == null ? today : to;
        if (fromDate.isAfter(toDate) || toDate.isAfter(today) || fromDate.isBefore(today.minusDays(29))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "事件查询范围必须在最近 30 天内");
        }
        return episodes.findByFamilyAndChildWithin(familyId, childId, fromDate, toDate);
    }

    public ChildRegulationReviewDraft draftReview(Long familyId, ChildRegulationReviewDraftRequest req) {
        if (!cloudAllowed.getAsBoolean()) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        if (req == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "复盘范围不能为空");
        }
        Family family = requireFamily(familyId);
        Long childId = req.childMemberId() == null ? defaultChildMemberId(familyId) : validateChildMember(familyId, req.childMemberId());
        int days = req.days() == null ? 14 : req.days();
        if (days < 1 || days > 30) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "复盘范围必须在 1-30 天内");
        }
        LocalDate end = familyToday(family);
        LocalDate start = end.minusDays(days - 1L);
        RegulationEvidence evidence = evidence(familyId, childId, start, end);
        if (evidence.aiEligibleEpisodes().isEmpty()) {
            throw new BusinessException(ErrorCode.NO_AI_ELIGIBLE_JOURNALS, "没有可用于 AI 共调复盘的事件记录");
        }
        ChildRegulationReviewOutput output = fakeResponseEnabled
                ? fakeOutput(evidence)
                : callModel(family, childId, evidence);
        ChildRegulationReviewOutput normalized = normalizeOutput(output, evidence);
        return new ChildRegulationReviewDraft(childId, start, end, evidence.coverage(), normalized.facts(),
                normalized.possibleTriggers(), normalized.connectionScript(), normalized.boundaryScript(),
                normalized.repairAction(), normalized.nextObservation(), normalized.supportNote(), normalized.confidence(),
                mergedMissing(evidence.coverage().missingEvidence(), normalized.missingEvidence()));
    }

    @Transactional
    public ChildRegulationReview createReview(Long familyId, ChildRegulationReviewRequest req) {
        if (req == null || req.windowStart() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "请先确认复盘范围");
        }
        Family family = requireFamily(familyId);
        Long childId = req.childMemberId() == null ? defaultChildMemberId(familyId) : validateChildMember(familyId, req.childMemberId());
        LocalDate end = familyToday(family);
        if (req.windowStart().isAfter(end) || req.windowStart().isBefore(end.minusDays(29))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "复盘范围必须在最近 30 天内");
        }
        RegulationEvidence evidence = evidence(familyId, childId, req.windowStart(), end);
        Instant now = Instant.now(clock);
        return reviews.insert(new ChildRegulationReview(
                null, familyId, childId, req.windowStart(), end,
                evidence.aiEligibleEpisodes().stream().map(ChildRegulationEpisode::id).toList(),
                evidence.feedbackTasks().stream().map(FamilyTask::id).toList(), evidence.coverage(),
                textList(req.facts(), 8, "事实最多 8 项"), textList(req.possibleTriggers(), 8, "可能诱因最多 8 项"),
                requiredText(req.connectionScript(), "连接话术不能为空", DETAIL_MAX_LENGTH, "连接话术最多 1000 字"),
                requiredText(req.boundaryScript(), "边界话术不能为空", DETAIL_MAX_LENGTH, "边界话术最多 1000 字"),
                requiredText(req.repairAction(), "修复动作不能为空", DETAIL_MAX_LENGTH, "修复动作最多 1000 字"),
                requiredText(req.nextObservation(), "下一次观察不能为空", DETAIL_MAX_LENGTH, "下一次观察最多 1000 字"),
                optionalText(req.supportNote(), DETAIL_MAX_LENGTH, "支持提示最多 1000 字"),
                normalizeConfidence(req.confidence()), null, now, now));
    }

    public List<ChildRegulationReview> listReviews(Long familyId, Long childMemberId, Integer limit) {
        Long childId = childMemberId == null ? defaultChildMemberId(familyId) : validateChildMember(familyId, childMemberId);
        int resolvedLimit = limit == null ? 8 : limit;
        if (resolvedLimit < 1 || resolvedLimit > 20) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "复盘数量必须在 1-20 之间");
        }
        return reviews.findRecentByFamilyAndChild(familyId, childId, resolvedLimit);
    }

    public TaskDraft taskDraft(Long familyId, Long reviewId) {
        ChildRegulationReview review = reviews.findByIdAndFamilyId(reviewId, familyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "情绪共调复盘不存在"));
        if (review.taskId() != null || tasks.findByFamilyIdAndSource(familyId, "child_regulation_review", reviewId).isPresent()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "这次共调复盘已转为任务");
        }
        String description = "来自小小少年情绪共调复盘：\n\n连接：" + review.connectionScript()
                + "\n\n边界：" + review.boundaryScript() + "\n\n修复：" + review.repairAction()
                + "\n\n下一次观察：" + review.nextObservation();
        return new TaskDraft("下次先连接：" + shorten(review.connectionScript(), 80), description,
                familyToday(familyId).plusDays(1), null, null, reviewSensitivity(review), "child_regulation_review", review.id(),
                review.confidence(), review.evidenceCoverage().missingEvidence().isEmpty() ? null : "证据还不完整，请在执行后补充反馈。");
    }

    private RegulationEvidence evidence(Long familyId, Long childId, LocalDate start, LocalDate end) {
        List<ChildRegulationEpisode> allEpisodes = episodes.findByFamilyAndChildWithin(familyId, childId, start, end);
        List<ChildRegulationEpisode> eligible = new ArrayList<>();
        int excluded = 0;
        for (ChildRegulationEpisode episode : allEpisodes) {
            if (journals.findById(episode.journalId()).map(DailyJournal::aiAllowed).orElse(false)) {
                eligible.add(episode);
            } else {
                excluded++;
            }
        }
        Family family = requireFamily(familyId);
        Instant from = start.atStartOfDay(familyZone(family)).toInstant();
        Instant until = end.plusDays(1).atStartOfDay(familyZone(family)).toInstant();
        List<FamilyTask> feedback = tasks.findChildRegulationFeedbackByChildWithin(familyId, childId, from, until);
        List<String> missing = new ArrayList<>();
        if (eligible.size() < 2) missing.add("可用于 AI 的情绪事件不足 2 次");
        if (feedback.isEmpty()) missing.add("还没有已完成或跳过的共调行动反馈");
        return new RegulationEvidence(allEpisodes, eligible, feedback,
                new ChildRegulationEvidenceCoverage(eligible.size(), feedback.size(), excluded, List.copyOf(missing)));
    }

    private ChildRegulationReviewOutput callModel(Family family, Long childId, RegulationEvidence evidence) {
        if (!providerConfigured) {
            throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                    "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        }
        BeanOutputConverter<ChildRegulationReviewOutput> converter = new BeanOutputConverter<>(ChildRegulationReviewOutput.class);
        String prompt = promptLoader.childEmotionCoRegulation()
                .replace("{context}", reviewContext(family, childId, evidence))
                .replace("{outputSchema}", converter.getFormat());
        try {
            ChildRegulationReviewOutput output = converter.convert(
                    extractJson(aiGateway.call("child-regulation-review", prompt, modelCaller)));
            if (output == null) throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回共调复盘为空");
            return output;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析共调复盘失败: " + e.getMessage());
        }
    }

    private String reviewContext(Family family, Long childId, RegulationEvidence evidence) {
        StringBuilder sb = new StringBuilder("# family\nname: ").append(family.name()).append("\ntimezone: ")
                .append(family.timezone()).append("\nchildMemberId: ").append(childId).append("\n");
        sb.append("\n# evidenceCoverage\nepisodes: ").append(evidence.coverage().episodeCount())
                .append("\ntaskFeedback: ").append(evidence.coverage().taskFeedbackCount())
                .append("\nexcludedPrivateEpisodes: ").append(evidence.coverage().excludedPrivateEpisodeCount())
                .append("\nmissingEvidence: ").append(String.join(" / ", evidence.coverage().missingEvidence())).append("\n");
        for (ChildRegulationEpisode episode : evidence.aiEligibleEpisodes()) {
            DailyJournal journal = journals.findById(episode.journalId()).orElse(null);
            sb.append("\n# episode\ndate: ").append(episode.episodeDate()).append("\ntrigger: ").append(value(episode.trigger()))
                    .append("\nsignals: ").append(String.join(" | ", episode.observedSignals()))
                    .append("\nfirstResponse: ").append(value(episode.parentFirstResponse()))
                    .append("\nboundary: ").append(value(episode.boundaryUsed())).append("\nrepair: ").append(value(episode.repairAttempt()))
                    .append("\noutcome: ").append(value(episode.recoveryOutcome())).append("\nintensity: ").append(episode.intensity())
                    .append("\nrawJournal: ").append(journal == null ? "" : journal.content()).append("\n");
        }
        for (FamilyTask task : evidence.feedbackTasks()) {
            sb.append("\n# actionFeedback\ntitle: ").append(task.title()).append("\nstatus: ").append(task.status())
                    .append("\nscore: ").append(task.feedbackScore()).append("\nnote: ").append(value(task.feedbackNote())).append("\n");
        }
        return sb.toString();
    }

    private ChildRegulationReviewOutput fakeOutput(RegulationEvidence evidence) {
        ChildRegulationEpisode latest = evidence.aiEligibleEpisodes().getFirst();
        String trigger = latest.trigger() == null ? "转换或要求被拒绝时" : latest.trigger();
        boolean support = evidence.aiEligibleEpisodes().stream().anyMatch(item -> "high".equals(item.intensity()))
                || evidence.aiEligibleEpisodes().size() >= 3;
        return new ChildRegulationReviewOutput(
                List.of("近期记录中出现了 " + trigger + " 的情绪事件", "照护者已尝试先回应并保持边界"),
                List.of("转换速度或当下疲劳可能让情绪更难恢复"),
                "我知道你现在很难受，我在这里陪你。", "你可以难过，但这件事现在不能继续。", "等情绪稍稳后，靠近并一起做一个很小的修复动作。",
                "下次先观察：在同一类转换前，提前预告后恢复是否更快。",
                support ? "若高强度情况持续或影响日常生活，可考虑咨询合格的专业支持。" : null,
                evidence.coverage().missingEvidence().isEmpty() ? 0.78 : 0.56, evidence.coverage().missingEvidence());
    }

    private ChildRegulationReviewOutput normalizeOutput(ChildRegulationReviewOutput output, RegulationEvidence evidence) {
        List<String> facts = textList(output.facts(), 8, "事实最多 8 项");
        if (facts.isEmpty()) facts = List.of("已记录 " + evidence.aiEligibleEpisodes().size() + " 次可用于复盘的情绪事件");
        String support = optionalText(output.supportNote(), DETAIL_MAX_LENGTH, "支持提示最多 1000 字");
        boolean needsSupportNote = evidence.aiEligibleEpisodes().stream().anyMatch(item -> "high".equals(item.intensity()))
                || evidence.aiEligibleEpisodes().size() >= 3;
        if (!needsSupportNote) support = null;
        return new ChildRegulationReviewOutput(facts, textList(output.possibleTriggers(), 8, "可能诱因最多 8 项"),
                requiredText(output.connectionScript(), "模型未提供连接话术", DETAIL_MAX_LENGTH, "连接话术最多 1000 字"),
                requiredText(output.boundaryScript(), "模型未提供边界话术", DETAIL_MAX_LENGTH, "边界话术最多 1000 字"),
                requiredText(output.repairAction(), "模型未提供修复动作", DETAIL_MAX_LENGTH, "修复动作最多 1000 字"),
                requiredText(output.nextObservation(), "模型未提供下一次观察", DETAIL_MAX_LENGTH, "下一次观察最多 1000 字"),
                support, clamp(output.confidence()), mergedMissing(evidence.coverage().missingEvidence(), output.missingEvidence()));
    }

    private Family requireFamily(Long familyId) {
        return families.findById(familyId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "家庭档案不存在"));
    }

    private String reviewSensitivity(ChildRegulationReview review) {
        String sensitivity = "normal";
        for (Long episodeId : review.sourceEpisodeIds()) {
            ChildRegulationEpisode episode = episodes.findById(episodeId).orElse(null);
            if (episode == null) continue;
            String candidate = journals.findById(episode.journalId()).map(DailyJournal::sensitivityLevel).orElse("normal");
            if ("sensitive".equals(candidate)) return "sensitive";
            if ("private".equals(candidate)) sensitivity = "private";
        }
        return sensitivity;
    }

    private Long defaultChildMemberId(Long familyId) {
        return members.findByFamilyId(familyId).stream().filter(member -> "child".equals(member.role())).map(Member::id)
                .findFirst().orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "请先在设置中添加孩子成员"));
    }

    private Long validateChildMember(Long familyId, Long memberId) {
        Member member = members.findByFamilyId(familyId).stream().filter(item -> item.id().equals(memberId)).findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "孩子成员不属于当前家庭"));
        if (!"child".equals(member.role())) throw new BusinessException(ErrorCode.VALIDATION_ERROR, "情绪共调必须关联孩子成员");
        return member.id();
    }

    private LocalDate familyToday(Long familyId) { return familyToday(requireFamily(familyId)); }
    private LocalDate familyToday(Family family) { return LocalDate.now(clock.withZone(familyZone(family))); }
    private ZoneId familyZone(Family family) {
        try { return ZoneId.of(family.timezone()); }
        catch (DateTimeException e) { throw new BusinessException(ErrorCode.VALIDATION_ERROR, "家庭时区无效"); }
    }
    private static Function<String, String> defaultModelCaller(ObjectProvider<ChatClient.Builder> provider) {
        return prompt -> provider.getObject().build().prompt().user(prompt).call().content();
    }
    private static String requiredText(String value, String blank, int max, String tooLong) {
        String result = optionalText(value, max, tooLong);
        if (result == null) throw new BusinessException(ErrorCode.VALIDATION_ERROR, blank);
        return result;
    }
    private static String optionalText(String value, int max, String tooLong) {
        if (value == null || value.isBlank()) return null;
        String result = value.trim();
        if (result.length() > max) throw new BusinessException(ErrorCode.VALIDATION_ERROR, tooLong);
        return result;
    }
    private static List<String> textList(List<String> values, int maxItems, String tooMany) {
        if (values == null) return List.of();
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String value : values) {
            String text = optionalText(value, LIST_ITEM_MAX_LENGTH, "列表项最多 240 字");
            if (text != null) normalized.add(text);
        }
        if (normalized.size() > maxItems) throw new BusinessException(ErrorCode.VALIDATION_ERROR, tooMany);
        return List.copyOf(normalized);
    }
    private static String normalizeEnum(String value, Set<String> allowed, String fallback, String message) {
        if (value == null || value.isBlank()) return fallback;
        String result = value.trim();
        if (!allowed.contains(result)) throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        return result;
    }
    private static double normalizeConfidence(Double confidence) { return clamp(confidence == null ? 0.5 : confidence); }
    private static double clamp(double value) { return Math.max(0, Math.min(1, value)); }
    private static String value(String text) { return text == null ? "" : text; }
    private static String shorten(String text, int limit) { return text.length() <= limit ? text : text.substring(0, limit - 1) + "…"; }
    private static List<String> mergedMissing(List<String> first, List<String> second) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        if (first != null) result.addAll(first); if (second != null) result.addAll(second);
        return List.copyOf(result);
    }
    private static String extractJson(String raw) {
        if (raw == null) throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型没有返回内容");
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n'); int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) trimmed = trimmed.substring(firstNewline + 1, lastFence).trim();
        }
        int start = trimmed.indexOf('{'); int end = trimmed.lastIndexOf('}');
        return start >= 0 && end > start ? trimmed.substring(start, end + 1) : trimmed;
    }

    private record RegulationEvidence(
            List<ChildRegulationEpisode> allEpisodes,
            List<ChildRegulationEpisode> aiEligibleEpisodes,
            List<FamilyTask> feedbackTasks,
            ChildRegulationEvidenceCoverage coverage) {}
}
