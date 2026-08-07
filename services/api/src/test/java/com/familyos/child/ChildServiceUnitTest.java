package com.familyos.child;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.journal.DailyJournal;
import com.familyos.journal.JournalRepository;
import com.familyos.journal.JournalService;
import com.familyos.memory.CandidateRepository;
import com.familyos.memory.MemoryRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.task.FamilyTask;
import com.familyos.task.TaskRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ChildServiceUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-07-02T16:30:00Z"), ZoneOffset.UTC);
    private static final Instant NOW = Instant.parse("2026-07-02T16:30:00Z");

    @Test
    void createPlaybookSupersedesExistingActivePlaybookAndIncrementsVersion() {
        TestDeps deps = deps(() -> true, true, true, prompt -> "{}");
        ChildRulePlaybook current = playbook(20L, "active", 3);
        when(deps.topics.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(topic("active")));
        when(deps.playbooks.findCurrentByTopic(1L, 10L)).thenReturn(Optional.of(current));
        when(deps.experiments.findCurrentByTopic(1L, 10L)).thenReturn(Optional.empty());
        when(deps.playbooks.insert(any())).thenAnswer(invocation -> withId(invocation.getArgument(0), 21L));

        ChildRulePlaybook created = deps.service.createPlaybook(1L, 10L, validPlaybookRequest(null, null));

        ArgumentCaptor<ChildRulePlaybook> inserted = ArgumentCaptor.forClass(ChildRulePlaybook.class);
        verify(deps.playbooks).supersedeCurrentByTopic(1L, 10L, NOW);
        verify(deps.playbooks).insert(inserted.capture());
        assertThat(inserted.getValue().status()).isEqualTo("active");
        assertThat(inserted.getValue().version()).isEqualTo(4);
        assertThat(created.id()).isEqualTo(21L);
        assertThat(created.version()).isEqualTo(4);
    }

    @Test
    void updatePlaybookRejectsMissingOrForeignPlaybook() {
        TestDeps deps = deps(() -> true, true, true, prompt -> "{}");
        when(deps.playbooks.findByIdAndFamilyId(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> deps.service.updatePlaybook(1L, 99L, validPlaybookRequest(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("规则剧本不存在");

        verify(deps.playbooks, never()).update(any());
    }

    @Test
    void draftPlaybookRejectsOutOfRangeEvidenceWindow() {
        TestDeps deps = deps(() -> true, true, true, prompt -> "{}");
        when(deps.topics.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(topic("active")));
        when(deps.families.findById(1L)).thenReturn(Optional.of(family()));

        assertThatThrownBy(() -> deps.service.draftPlaybookFromReview(
                1L,
                10L,
                new ChildRulePlaybookDraftRequest(null, null, 31)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("剧本草稿证据窗口必须在 1-30 天之间");
    }

    @Test
    void draftEveningReviewRejectsFutureDate() {
        TestDeps deps = deps(() -> true, true, true, prompt -> "{}");
        when(deps.topics.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(topic("active")));
        when(deps.families.findById(1L)).thenReturn(Optional.of(family()));

        assertThatThrownBy(() -> deps.service.draftEveningReview(
                1L,
                10L,
                new ChildEveningReviewDraftRequest("今天给两个选择后更顺利", LocalDate.parse("2026-07-04"))))
                .isInstanceOf(BusinessException.class)
                .hasMessage("复盘日期不能晚于今天");
    }

    @Test
    void playbookDraftPromptIncludesPlaybookExperimentFactsAndTaskFeedback() {
        AtomicReference<String> capturedPrompt = new AtomicReference<>();
        TestDeps deps = deps(() -> true, false, true, prompt -> {
            capturedPrompt.set(prompt);
            return playbookDraftJson();
        });
        when(deps.promptLoader.childRulePlaybook()).thenReturn("SYSTEM\n{context}\nSCHEMA\n{outputSchema}");
        when(deps.families.findById(1L)).thenReturn(Optional.of(family()));
        when(deps.members.findByFamilyId(1L)).thenReturn(List.of(childMember()));
        when(deps.topics.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(topic("active")));
        when(deps.experiments.findCurrentByTopic(1L, 10L)).thenReturn(Optional.of(experiment()));
        when(deps.playbooks.findCurrentByTopic(1L, 10L)).thenReturn(Optional.of(playbook(50L, "active", 2)));
        when(deps.reviews.findLatestByTopic(1L, 10L)).thenReturn(Optional.of(review()));
        when(deps.entries.findRecentByTopic(eq(1L), eq(10L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(entry()));
        when(deps.reviews.findRecentByTopic(eq(1L), eq(10L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(review()));
        when(deps.tasks.findByFamilyId(1L, null, null)).thenReturn(List.of(feedbackTask()));

        ChildRulePlaybookDraft draft = deps.service.draftPlaybookFromReview(
                1L,
                10L,
                new ChildRulePlaybookDraftRequest(null, null, 7));

        assertThat(draft.draft().experimentId()).isEqualTo(40L);
        assertThat(draft.draft().createdFromReviewId()).isEqualTo(30L);
        assertThat(capturedPrompt.get())
                .contains("# currentPlaybook")
                .contains("title: 当前睡前规则")
                .contains("# currentExperiment")
                .contains("strategySteps: 提前预告 / 给两个选择")
                .contains("# evidenceWindow")
                .contains("workedResponses: 给出可接受选择")
                .contains("# recentEntries")
                .contains("reaction 哭闹")
                .contains("# taskFeedback")
                .contains("taskId 80")
                .contains("score 4")
                .contains("note 有帮助");
    }

    @Test
    void weeklyDraftRejectsWeekThatDoesNotStartOnMonday() {
        TestDeps deps = deps(() -> true, true, true, prompt -> "{}");
        when(deps.topics.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(topic("active")));
        when(deps.families.findById(1L)).thenReturn(Optional.of(family()));

        assertThatThrownBy(() -> deps.service.draftWeeklyReview(
                1L,
                10L,
                new ChildWeeklyRuleReviewDraftRequest(LocalDate.parse("2026-06-23"))))
                .isInstanceOf(BusinessException.class)
                .hasMessage("每周复盘必须从周一开始");
    }

    @Test
    void weeklyDraftPromptExcludesEntriesWhoseJournalDisallowsAi() {
        AtomicReference<String> capturedPrompt = new AtomicReference<>();
        TestDeps deps = deps(() -> true, false, true, prompt -> {
            capturedPrompt.set(prompt);
            return weeklyDraftJson();
        });
        ChildGrowthEntry privateEntry = new ChildGrowthEntry(
                71L,
                1L,
                10L,
                91L,
                LocalDate.parse("2026-06-24"),
                "睡前规则",
                "私密场景",
                "私密反应",
                "私密处理",
                "私密结果",
                null,
                "medium",
                NOW,
                NOW);
        when(deps.promptLoader.childWeeklyRuleReview()).thenReturn("SYSTEM\n{context}\nSCHEMA\n{outputSchema}");
        when(deps.families.findById(1L)).thenReturn(Optional.of(family()));
        when(deps.topics.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(topic("active")));
        when(deps.entries.findByFamilyId(1L, 10L, LocalDate.parse("2026-06-22"), LocalDate.parse("2026-06-28")))
                .thenReturn(List.of(entry(), privateEntry));
        when(deps.journals.findById(90L)).thenReturn(Optional.of(journal(90L, true)));
        when(deps.journals.findById(91L)).thenReturn(Optional.of(journal(91L, false)));
        when(deps.reviews.findRecentByTopic(1L, 10L, LocalDate.parse("2026-06-22"), LocalDate.parse("2026-06-28")))
                .thenReturn(List.of());
        when(deps.tasks.findChildRuleFeedbackByTopicWithin(eq(1L), eq(10L), any(Instant.class), any(Instant.class)))
                .thenReturn(List.of());
        when(deps.experiments.findCurrentByTopic(1L, 10L)).thenReturn(Optional.of(experiment()));
        when(deps.playbooks.findCurrentByTopic(1L, 10L)).thenReturn(Optional.empty());

        ChildWeeklyRuleReviewDraft draft = deps.service.draftWeeklyReview(
                1L,
                10L,
                new ChildWeeklyRuleReviewDraftRequest(LocalDate.parse("2026-06-22")));

        assertThat(draft.evidenceCoverage().entryCount()).isEqualTo(1);
        assertThat(draft.evidenceCoverage().excludedPrivateEntryCount()).isEqualTo(1);
        assertThat(capturedPrompt.get()).contains("scene 第二本绘本开始前").doesNotContain("私密场景");
    }

    @Test
    void weeklyDraftUsesFeedbackCompletedDuringTheWeekRegardlessOfSourceReviewDate() {
        AtomicReference<String> capturedPrompt = new AtomicReference<>();
        TestDeps deps = deps(() -> true, false, true, prompt -> {
            capturedPrompt.set(prompt);
            return weeklyDraftJson();
        });
        when(deps.promptLoader.childWeeklyRuleReview()).thenReturn("SYSTEM\n{context}\nSCHEMA\n{outputSchema}");
        when(deps.families.findById(1L)).thenReturn(Optional.of(family()));
        when(deps.topics.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(topic("active")));
        when(deps.entries.findByFamilyId(1L, 10L, LocalDate.parse("2026-06-22"), LocalDate.parse("2026-06-28")))
                .thenReturn(List.of(entry()));
        when(deps.journals.findById(90L)).thenReturn(Optional.of(journal(90L, true)));
        when(deps.reviews.findRecentByTopic(1L, 10L, LocalDate.parse("2026-06-22"), LocalDate.parse("2026-06-28")))
                .thenReturn(List.of());
        when(deps.tasks.findChildRuleFeedbackByTopicWithin(eq(1L), eq(10L), any(Instant.class), any(Instant.class)))
                .thenReturn(List.of(feedbackTask()));
        when(deps.experiments.findCurrentByTopic(1L, 10L)).thenReturn(Optional.of(experiment()));
        when(deps.playbooks.findCurrentByTopic(1L, 10L)).thenReturn(Optional.empty());

        ChildWeeklyRuleReviewDraft draft = deps.service.draftWeeklyReview(
                1L,
                10L,
                new ChildWeeklyRuleReviewDraftRequest(LocalDate.parse("2026-06-22")));

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(deps.tasks).findChildRuleFeedbackByTopicWithin(eq(1L), eq(10L), from.capture(), to.capture());
        assertThat(from.getValue()).isEqualTo(Instant.parse("2026-06-21T16:00:00Z"));
        assertThat(to.getValue()).isEqualTo(Instant.parse("2026-06-28T16:00:00Z"));
        assertThat(draft.evidenceCoverage().taskFeedbackCount()).isEqualTo(1);
        assertThat(capturedPrompt.get()).contains("score 4").contains("note 有帮助");
    }

    @Test
    void weeklyMemoryCandidateRequiresStabilizeDecision() {
        TestDeps deps = deps(() -> true, true, true, prompt -> "{}");
        when(deps.weeklyReviews.findByIdAndFamilyId(90L, 1L)).thenReturn(Optional.of(weeklyReview("pause")));

        assertThatThrownBy(() -> deps.service.memoryCandidatesFromWeeklyReview(1L, 90L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("只有稳定沉淀的周度结论可以创建成长记忆候选");
    }

    @Test
    void homeInsightKeepsOneQuietWeeklyPromptWhenMultipleTopicsAreDue() {
        TestDeps deps = deps(() -> true, true, true, prompt -> "{}");
        ChildGrowthTopic secondTopic = new ChildGrowthTopic(
                11L, 1L, 2L, "玩具收纳", "rule_building", "睡前收纳", "active", NOW, NOW);
        when(deps.families.findById(1L)).thenReturn(Optional.of(family()));
        when(deps.topics.findByFamilyId(1L, "active")).thenReturn(List.of(topic("active"), secondTopic));
        when(deps.weeklyReviews.findByTopicAndWeekStart(1L, 10L, LocalDate.parse("2026-06-22")))
                .thenReturn(Optional.empty());
        when(deps.weeklyReviews.findByTopicAndWeekStart(1L, 11L, LocalDate.parse("2026-06-22")))
                .thenReturn(Optional.empty());
        when(deps.reviews.findLatestByTopic(1L, 10L)).thenReturn(Optional.empty());
        when(deps.experiments.findCurrentByTopic(1L, 10L)).thenReturn(Optional.empty());
        when(deps.entries.countRecentByTopic(1L, 10L, LocalDate.parse("2026-06-27"), LocalDate.parse("2026-07-03")))
                .thenReturn(2);

        ChildHomeInsight insight = deps.service.homeInsight(1L);

        assertThat(insight.topic().id()).isEqualTo(10L);
        assertThat(insight.weeklyReviewDue()).isTrue();
        assertThat(insight.weeklyReviewDueCount()).isEqualTo(2);
        assertThat(insight.dueWeekStart()).isEqualTo(LocalDate.parse("2026-06-22"));
    }

    private static TestDeps deps(
            BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller) {
        ChildTopicRepository topics = mock(ChildTopicRepository.class);
        ChildEntryRepository entries = mock(ChildEntryRepository.class);
        ChildReviewRepository reviews = mock(ChildReviewRepository.class);
        ChildExperimentRepository experiments = mock(ChildExperimentRepository.class);
        ChildPlaybookRepository playbooks = mock(ChildPlaybookRepository.class);
        ChildWeeklyReviewRepository weeklyReviews = mock(ChildWeeklyReviewRepository.class);
        FamilyRepository families = mock(FamilyRepository.class);
        MemberRepository members = mock(MemberRepository.class);
        JournalService journalService = mock(JournalService.class);
        JournalRepository journalRepository = mock(JournalRepository.class);
        TaskRepository tasks = mock(TaskRepository.class);
        CandidateRepository candidates = mock(CandidateRepository.class);
        MemoryRepository memories = mock(MemoryRepository.class);
        PromptLoader promptLoader = mock(PromptLoader.class);
        ChildService service = new ChildService(
                topics,
                entries,
                reviews,
                experiments,
                playbooks,
                weeklyReviews,
                families,
                members,
                journalService,
                journalRepository,
                tasks,
                candidates,
                memories,
                promptLoader,
                cloudAllowed,
                fakeResponseEnabled,
                providerConfigured,
                modelCaller,
                CLOCK);
        return new TestDeps(
                service,
                topics,
                entries,
                reviews,
                experiments,
                playbooks,
                families,
                members,
                tasks,
                promptLoader,
                journalRepository,
                weeklyReviews);
    }

    private static Family family() {
        return new Family(1L, "我的家庭", "Asia/Shanghai", NOW, NOW);
    }

    private static Member childMember() {
        return new Member(2L, 1L, "孩子", "child", LocalDate.parse("2024-07-01"), null, NOW, NOW);
    }

    private static ChildGrowthTopic topic(String status) {
        return new ChildGrowthTopic(10L, 1L, 2L, "睡前规则", "rule_building", "第二本绘本规则", status, NOW, NOW);
    }

    private static ChildRuleExperiment experiment() {
        return new ChildRuleExperiment(
                40L,
                1L,
                10L,
                "睡前提前预告",
                "提前说明最后一本，减少突然切换。",
                List.of("提前预告", "给两个选择"),
                "孩子能在一次提醒后开始配合",
                LocalDate.parse("2026-07-01"),
                null,
                "active",
                null,
                NOW,
                NOW);
    }

    private static ChildRuleReview review() {
        return new ChildRuleReview(
                30L,
                1L,
                10L,
                LocalDate.parse("2026-07-03"),
                List.of(70L),
                "给两个选择比直接命令更有效。",
                List.of("切换太突然"),
                List.of("给出可接受选择"),
                List.of("提前预告时间"),
                "继续提前预告",
                List.of("第二本开始前说明最后一本"),
                40L,
                "continue",
                "仍有观察价值",
                50L,
                "保留两个选择话术",
                80L,
                NOW,
                NOW);
    }

    private static ChildWeeklyRuleReview weeklyReview(String decision) {
        return new ChildWeeklyRuleReview(
                90L,
                1L,
                10L,
                50L,
                2,
                40L,
                NOW,
                LocalDate.parse("2026-06-22"),
                LocalDate.parse("2026-06-28"),
                List.of(70L),
                List.of(30L),
                List.of(80L),
                new ChildWeeklyEvidenceCoverage(3, 1, 2, 0, List.of()),
                "本周结论",
                List.of("观察"),
                List.of("有效"),
                List.of("卡点"),
                List.of("原因"),
                decision,
                "决定原因",
                "下周焦点",
                "下周行动",
                List.of("行动步骤"),
                null,
                null,
                null,
                NOW,
                NOW);
    }

    private static ChildGrowthEntry entry() {
        return new ChildGrowthEntry(
                70L,
                1L,
                10L,
                90L,
                LocalDate.parse("2026-07-03"),
                "睡前规则",
                "第二本绘本开始前",
                "哭闹",
                "给出可接受选择",
                "较快平复",
                "继续观察关灯选择",
                "medium",
                NOW,
                NOW);
    }

    private static DailyJournal journal(Long id, boolean aiAllowed) {
        return new DailyJournal(
                id,
                1L,
                null,
                LocalDate.parse("2026-06-23"),
                "记录",
                List.of(2L),
                List.of("育儿"),
                null,
                false,
                null,
                null,
                "normal",
                aiAllowed,
                true,
                NOW,
                NOW);
    }

    private static FamilyTask feedbackTask() {
        return new FamilyTask(
                80L,
                1L,
                "今晚提前预告",
                "第二本开始前说明最后一本",
                2L,
                LocalDate.parse("2026-07-03"),
                LocalTime.parse("20:30"),
                "done",
                "child_rule_review",
                30L,
                "normal",
                4,
                "有帮助",
                NOW,
                NOW);
    }

    private static ChildRulePlaybook playbook(Long id, String status, int version) {
        return new ChildRulePlaybook(
                id,
                1L,
                10L,
                40L,
                "当前睡前规则",
                "稳定睡前切换",
                "第二本绘本开始前",
                List.of("提前预告", "给两个选择"),
                List.of("读完这本就关灯"),
                List.of("临时增加第三本"),
                List.of("先确认情绪", "只重复一次规则"),
                "孩子能接受关灯",
                "孩子对选择反应更好",
                status,
                version,
                30L,
                NOW,
                NOW);
    }

    private static ChildRulePlaybookRequest validPlaybookRequest(Long experimentId, Long reviewId) {
        return new ChildRulePlaybookRequest(
                experimentId,
                "睡前规则剧本",
                "稳定睡前切换",
                "第二本绘本开始前",
                List.of("提前预告", "给两个选择"),
                List.of("读完这本就关灯"),
                List.of("临时增加第三本"),
                List.of("先确认情绪"),
                "孩子能接受关灯",
                "来自近期记录",
                reviewId);
    }

    private static ChildRulePlaybook withId(ChildRulePlaybook playbook, Long id) {
        return new ChildRulePlaybook(
                id,
                playbook.familyId(),
                playbook.topicId(),
                playbook.experimentId(),
                playbook.title(),
                playbook.goal(),
                playbook.scenario(),
                playbook.actionSteps(),
                playbook.scripts(),
                playbook.avoidances(),
                playbook.fallbackSteps(),
                playbook.successSignal(),
                playbook.evidenceSummary(),
                playbook.status(),
                playbook.version(),
                playbook.createdFromReviewId(),
                playbook.createdAt(),
                playbook.updatedAt());
    }

    private static String playbookDraftJson() {
        return """
                {
                  "draft": {
                    "experimentId": null,
                    "title": "更新后的睡前规则",
                    "goal": "稳定睡前切换",
                    "scenario": "第二本绘本开始前",
                    "actionSteps": ["提前预告"],
                    "scripts": ["读完这本就关灯"],
                    "avoidances": ["增加第三本"],
                    "fallbackSteps": ["先确认情绪"],
                    "successSignal": "孩子能接受关灯",
                    "evidenceSummary": "来自近期记录",
                    "createdFromReviewId": null
                  },
                  "tonightAction": {
                    "title": "提前预告",
                    "trigger": "第二本绘本前",
                    "script": "读完这本就关灯",
                    "fallback": "哭闹时先确认情绪"
                  },
                  "confidence": 0.8,
                  "missingEvidence": []
                }
                """;
    }

    private static String weeklyDraftJson() {
        return """
                {
                  "weekStart": "2026-06-22",
                  "weekEnd": "2026-06-28",
                  "evidenceCoverage": {
                    "entryCount": 1,
                    "taskFeedbackCount": 0,
                    "dailyReviewCount": 0,
                    "excludedPrivateEntryCount": 1,
                    "missingEvidence": ["至少再记录 2 次真实规则事件"]
                  },
                  "summary": "本周先继续观察睡前切换。",
                  "observedPatterns": ["切换前预告更容易被接受"],
                  "whatWorked": ["给出两个选择"],
                  "stuckPoints": ["仍会哭闹"],
                  "possibleReasons": ["切换需要更多预期"],
                  "decision": "continue",
                  "decisionReason": "证据仍少",
                  "nextWeekFocus": "补足三次真实观察。",
                  "nextActionTitle": "睡前提前预告",
                  "nextActionSteps": ["第二本开始前说明最后一本"],
                  "playbookUpdateDraft": null,
                  "experimentUpdateDraft": null,
                  "confidence": 0.6,
                  "missingEvidence": ["至少再记录 2 次真实规则事件"]
                }
                """;
    }

    private record TestDeps(
            ChildService service,
            ChildTopicRepository topics,
            ChildEntryRepository entries,
            ChildReviewRepository reviews,
            ChildExperimentRepository experiments,
            ChildPlaybookRepository playbooks,
            FamilyRepository families,
            MemberRepository members,
            TaskRepository tasks,
            PromptLoader promptLoader,
            JournalRepository journals,
            ChildWeeklyReviewRepository weeklyReviews) {}
}
