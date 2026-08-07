package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.MemberRepository;
import com.familyos.journal.AiSuggestion;
import com.familyos.journal.DailyJournal;
import com.familyos.journal.JournalService;
import com.familyos.journal.SuggestionRepository;
import com.familyos.memory.CandidateRepository;
import com.familyos.memory.MemoryCandidate;
import com.familyos.shared.web.BusinessException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class FamilyCoachServiceUnitTest {

    @Test
    void normalizeTrimsModelOutputAndFiltersEmptyItems() {
        DailySummaryOutput output = new DailySummaryOutput(
                "  今天整体平稳  ",
                List.of("  正向互动  ", " "),
                List.of("  早点休息  ", ""),
                new DailySummaryOutput.TomorrowAction(
                        "  明天说一句谢谢  ",
                        "  具体表达更容易被听见  ",
                        List.of("  找一个自然时刻  ", " "),
                        "  谢谢你刚才帮忙  "),
                List.of(
                        new DailySummaryOutput.MemoryCandidate(
                                "  值得保存  ",
                                "  一起读绘本  ",
                                "  家庭互动  ",
                                "private",
                                Arrays.asList(1L, 1L, null)),
                        new DailySummaryOutput.MemoryCandidate(
                                " ",
                                "无标题候选不应保留",
                                null,
                                "normal",
                                List.of(2L))),
                List.of(
                        new DailySummaryOutput.RiskFlag(" low ", "  注意休息  ", " 模型自称可以诊断 "),
                        new DailySummaryOutput.RiskFlag("critical", "  需要关注  ", " 模型自定义边界 "),
                        new DailySummaryOutput.RiskFlag("medium", " ", "blank message")));

        DailySummaryOutput normalized = FamilyCoachService.normalize(output);

        assertThat(normalized.summary()).isEqualTo("今天整体平稳");
        assertThat(normalized.positiveSignals()).containsExactly("正向互动");
        assertThat(normalized.attentionPoints()).containsExactly("早点休息");
        assertThat(normalized.tomorrowAction().title()).isEqualTo("明天说一句谢谢");
        assertThat(normalized.tomorrowAction().steps()).containsExactly("找一个自然时刻");
        assertThat(normalized.memoryCandidates()).hasSize(1);
        assertThat(normalized.memoryCandidates().getFirst().title()).isEqualTo("值得保存");
        assertThat(normalized.memoryCandidates().getFirst().sourceJournalIds()).containsExactly(1L);
        assertThat(normalized.riskFlags()).hasSize(2);
        assertThat(normalized.riskFlags().getFirst().level()).isEqualTo("low");
        assertThat(normalized.riskFlags().getFirst().message()).isEqualTo("注意休息");
        assertThat(normalized.riskFlags().getFirst().boundary()).isEqualTo("不诊断，只建议关注或专业求助");
        assertThat(normalized.riskFlags().get(1).level()).isEqualTo("medium");
        assertThat(normalized.riskFlags().get(1).boundary()).isEqualTo("不诊断，只建议关注或专业求助");
    }

    @Test
    void normalizeRejectsMissingSummaryOrActionTitle() {
        assertThatThrownBy(() -> FamilyCoachService.normalize(new DailySummaryOutput(
                " ",
                List.of(),
                List.of(),
                new DailySummaryOutput.TomorrowAction("行动", null, List.of(), null),
                List.of(),
                List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessage("模型返回缺少总结");

        assertThatThrownBy(() -> FamilyCoachService.normalize(new DailySummaryOutput(
                "总结",
                List.of(),
                List.of(),
                null,
                List.of(),
                List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessage("模型返回缺少明日行动");

        assertThatThrownBy(() -> FamilyCoachService.normalize(new DailySummaryOutput(
                "总结",
                List.of(),
                List.of(),
                new DailySummaryOutput.TomorrowAction(" ", null, List.of(), null),
                List.of(),
                List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessage("模型返回缺少明日行动标题");
    }

    @Test
    void normalizeBoundsModelOutputLengthsBeforePersistence() {
        DailySummaryOutput output = new DailySummaryOutput(
                "总".repeat(2500),
                List.of("优".repeat(300)),
                List.of("注".repeat(300)),
                new DailySummaryOutput.TomorrowAction(
                        "题".repeat(180),
                        "因".repeat(700),
                        List.of("步".repeat(300)),
                        "话".repeat(700)),
                List.of(new DailySummaryOutput.MemoryCandidate(
                        "记".repeat(180),
                        "内".repeat(2500),
                        "由".repeat(700),
                        "normal",
                        List.of(1L))),
                List.of(new DailySummaryOutput.RiskFlag("high", "险".repeat(700), "模型边界")));

        DailySummaryOutput normalized = FamilyCoachService.normalize(output);

        assertThat(normalized.summary()).hasSize(2000);
        assertThat(normalized.positiveSignals().getFirst()).hasSize(240);
        assertThat(normalized.attentionPoints().getFirst()).hasSize(240);
        assertThat(normalized.tomorrowAction().title()).hasSize(120);
        assertThat(normalized.tomorrowAction().reason()).hasSize(500);
        assertThat(normalized.tomorrowAction().steps().getFirst()).hasSize(240);
        assertThat(normalized.tomorrowAction().suggestedWords()).hasSize(500);
        assertThat(normalized.memoryCandidates().getFirst().title()).hasSize(120);
        assertThat(normalized.memoryCandidates().getFirst().content()).hasSize(2000);
        assertThat(normalized.memoryCandidates().getFirst().reason()).hasSize(500);
        assertThat(normalized.riskFlags().getFirst().message()).hasSize(500);
    }

    @Test
    void generateSummaryUsesInjectedClockForSavedRows() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-19T08:00:00Z"), ZoneOffset.UTC);
        FamilyRepository families = mock(FamilyRepository.class);
        MemberRepository members = mock(MemberRepository.class);
        JournalService journals = mock(JournalService.class);
        AiSummaryRepository summaries = mock(AiSummaryRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        CandidateRepository candidates = mock(CandidateRepository.class);
        ContextAssembler assembler = mock(ContextAssembler.class);
        PromptLoader promptLoader = mock(PromptLoader.class);
        LocalDate date = LocalDate.parse("2026-06-19");
        DailyJournal journal = journal(100L, date);

        when(families.findById(1L)).thenReturn(Optional.of(family()));
        when(members.findByFamilyId(1L)).thenReturn(List.of());
        when(journals.byDate(1L, date)).thenReturn(List.of(journal));
        when(journals.recent(1L, date.minusDays(7), date)).thenReturn(List.of());
        when(promptLoader.version()).thenReturn("v1");
        when(promptLoader.dailySummary()).thenReturn("{context}\n{outputSchema}");
        when(assembler.assemble(any(), any(), any(), any(), any())).thenReturn("context");
        when(summaries.findByFamilyIdAndJournalDate(1L, date)).thenReturn(Optional.empty());
        when(summaries.save(any())).thenAnswer(invocation -> withId((AiSummary) invocation.getArgument(0), 10L));
        when(suggestions.findBySourceSummaryId(10L)).thenReturn(List.of());
        when(suggestions.save(any())).thenAnswer(invocation -> withId((AiSuggestion) invocation.getArgument(0), 20L));
        when(candidates.save(any())).thenAnswer(invocation -> withId((MemoryCandidate) invocation.getArgument(0), 30L));

        FamilyCoachService service = new FamilyCoachService(
                families,
                members,
                journals,
                summaries,
                suggestions,
                candidates,
                assembler,
                promptLoader,
                () -> true,
                "deepseek-chat",
                ignored -> modelResponse(100L),
                true,
                clock);

        SummaryResult result = service.generateSummary(1L, date);

        assertThat(result.summary().createdAt()).isEqualTo(Instant.parse("2026-06-19T08:00:00Z"));
        assertThat(result.summary().updatedAt()).isEqualTo(Instant.parse("2026-06-19T08:00:00Z"));
        assertThat(result.suggestion().createdAt()).isEqualTo(Instant.parse("2026-06-19T08:00:00Z"));
        assertThat(result.suggestion().updatedAt()).isEqualTo(Instant.parse("2026-06-19T08:00:00Z"));
        assertThat(result.candidates()).hasSize(1);
        assertThat(result.candidates().getFirst().createdAt()).isEqualTo(Instant.parse("2026-06-19T08:00:00Z"));
        assertThat(result.candidates().getFirst().updatedAt()).isEqualTo(Instant.parse("2026-06-19T08:00:00Z"));
    }

    @Test
    void regenerateSummaryCreatesNewPendingSuggestionWhenExistingSuggestionHasFeedback() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-19T08:00:00Z"), ZoneOffset.UTC);
        FamilyRepository families = mock(FamilyRepository.class);
        MemberRepository members = mock(MemberRepository.class);
        JournalService journals = mock(JournalService.class);
        AiSummaryRepository summaries = mock(AiSummaryRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        CandidateRepository candidates = mock(CandidateRepository.class);
        ContextAssembler assembler = mock(ContextAssembler.class);
        PromptLoader promptLoader = mock(PromptLoader.class);
        LocalDate date = LocalDate.parse("2026-06-19");
        DailyJournal journal = journal(100L, date);
        Instant existingCreatedAt = Instant.parse("2026-06-18T08:00:00Z");
        AiSummary existingSummary = summary(10L, date, existingCreatedAt, true);
        AiSuggestion handledSuggestion = suggestion(20L, 10L, "done", 5, "已执行", existingCreatedAt);

        when(families.findById(1L)).thenReturn(Optional.of(family()));
        when(members.findByFamilyId(1L)).thenReturn(List.of());
        when(journals.byDate(1L, date)).thenReturn(List.of(journal));
        when(journals.recent(1L, date.minusDays(7), date)).thenReturn(List.of());
        when(promptLoader.version()).thenReturn("v1");
        when(promptLoader.dailySummary()).thenReturn("{context}\n{outputSchema}");
        when(assembler.assemble(any(), any(), any(), any(), any())).thenReturn("context");
        when(summaries.findByFamilyIdAndJournalDate(1L, date)).thenReturn(Optional.of(existingSummary));
        when(summaries.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(suggestions.findBySourceSummaryId(10L)).thenReturn(List.of(handledSuggestion));
        when(suggestions.save(any())).thenAnswer(invocation -> withId((AiSuggestion) invocation.getArgument(0), 21L));
        when(candidates.save(any())).thenAnswer(invocation -> withId((MemoryCandidate) invocation.getArgument(0), 31L));

        FamilyCoachService service = new FamilyCoachService(
                families,
                members,
                journals,
                summaries,
                suggestions,
                candidates,
                assembler,
                promptLoader,
                () -> true,
                "deepseek-chat",
                ignored -> modelResponse(100L),
                true,
                clock);

        SummaryResult result = service.generateSummary(1L, date);

        assertThat(result.summary().id()).isEqualTo(10L);
        assertThat(result.summary().createdAt()).isEqualTo(existingCreatedAt);
        assertThat(result.summary().updatedAt()).isEqualTo(Instant.parse("2026-06-19T08:00:00Z"));
        assertThat(result.summary().stale()).isFalse();
        assertThat(result.suggestion().id()).isEqualTo(21L);
        assertThat(result.suggestion().status()).isEqualTo("pending");
        assertThat(result.suggestion().feedbackScore()).isNull();
        assertThat(result.suggestion().feedbackNote()).isNull();
        assertThat(result.suggestion().createdAt()).isEqualTo(Instant.parse("2026-06-19T08:00:00Z"));
        assertThat(result.candidates()).hasSize(1);

        ArgumentCaptor<AiSuggestion> suggestionCaptor = ArgumentCaptor.forClass(AiSuggestion.class);
        verify(suggestions).save(suggestionCaptor.capture());
        assertThat(suggestionCaptor.getValue().id()).isNull();
        verify(candidates).deletePendingBySourceSummaryId(10L);
    }

    @Test
    void generateSummaryDropsMemoryCandidateReferencingMemoryDisallowedJournal() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-19T08:00:00Z"), ZoneOffset.UTC);
        FamilyRepository families = mock(FamilyRepository.class);
        MemberRepository members = mock(MemberRepository.class);
        JournalService journals = mock(JournalService.class);
        AiSummaryRepository summaries = mock(AiSummaryRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        CandidateRepository candidates = mock(CandidateRepository.class);
        ContextAssembler assembler = mock(ContextAssembler.class);
        PromptLoader promptLoader = mock(PromptLoader.class);
        LocalDate date = LocalDate.parse("2026-06-19");
        DailyJournal memoryAllowed = journal(100L, date, true);
        DailyJournal memoryDisallowed = journal(101L, date, false);

        when(families.findById(1L)).thenReturn(Optional.of(family()));
        when(members.findByFamilyId(1L)).thenReturn(List.of());
        when(journals.byDate(1L, date)).thenReturn(List.of(memoryAllowed, memoryDisallowed));
        when(journals.recent(1L, date.minusDays(7), date)).thenReturn(List.of());
        when(promptLoader.version()).thenReturn("v1");
        when(promptLoader.dailySummary()).thenReturn("{context}\n{outputSchema}");
        when(assembler.assemble(any(), any(), any(), any(), any())).thenReturn("context");
        when(summaries.findByFamilyIdAndJournalDate(1L, date)).thenReturn(Optional.empty());
        when(summaries.save(any())).thenAnswer(invocation -> withId((AiSummary) invocation.getArgument(0), 10L));
        when(suggestions.findBySourceSummaryId(10L)).thenReturn(List.of());
        when(suggestions.save(any())).thenAnswer(invocation -> withId((AiSuggestion) invocation.getArgument(0), 20L));

        FamilyCoachService service = new FamilyCoachService(
                families,
                members,
                journals,
                summaries,
                suggestions,
                candidates,
                assembler,
                promptLoader,
                () -> true,
                "deepseek-chat",
                ignored -> modelResponse(101L),
                true,
                clock);

        SummaryResult result = service.generateSummary(1L, date);

        assertThat(result.candidates()).isEmpty();
        verify(candidates).deletePendingBySourceSummaryId(10L);
        verify(candidates, never()).save(any());
    }

    @Test
    void generateSummaryRejectsUnconfiguredProviderBeforeCallingModelOrWritingRows() {
        FamilyRepository families = mock(FamilyRepository.class);
        MemberRepository members = mock(MemberRepository.class);
        JournalService journals = mock(JournalService.class);
        AiSummaryRepository summaries = mock(AiSummaryRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        CandidateRepository candidates = mock(CandidateRepository.class);
        ContextAssembler assembler = mock(ContextAssembler.class);
        PromptLoader promptLoader = mock(PromptLoader.class);
        LocalDate date = LocalDate.parse("2026-06-19");

        when(families.findById(1L)).thenReturn(Optional.of(family()));
        when(members.findByFamilyId(1L)).thenReturn(List.of());
        when(journals.byDate(1L, date)).thenReturn(List.of(journal(100L, date)));

        FamilyCoachService service = new FamilyCoachService(
                families,
                members,
                journals,
                summaries,
                suggestions,
                candidates,
                assembler,
                promptLoader,
                () -> true,
                "deepseek-chat",
                ignored -> modelResponse(100L),
                false,
                Clock.fixed(Instant.parse("2026-06-19T08:00:00Z"), ZoneOffset.UTC));

        assertThatThrownBy(() -> service.generateSummary(1L, date))
                .isInstanceOf(BusinessException.class)
                .hasMessage("AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
        verifyNoInteractions(summaries, suggestions, candidates, assembler, promptLoader);
    }

    @Test
    void generateSummaryDoesNotWriteRowsWhenModelCallFails() {
        FamilyRepository families = mock(FamilyRepository.class);
        MemberRepository members = mock(MemberRepository.class);
        JournalService journals = mock(JournalService.class);
        AiSummaryRepository summaries = mock(AiSummaryRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        CandidateRepository candidates = mock(CandidateRepository.class);
        ContextAssembler assembler = mock(ContextAssembler.class);
        PromptLoader promptLoader = mock(PromptLoader.class);
        LocalDate date = LocalDate.parse("2026-06-19");

        when(families.findById(1L)).thenReturn(Optional.of(family()));
        when(members.findByFamilyId(1L)).thenReturn(List.of());
        when(journals.byDate(1L, date)).thenReturn(List.of(journal(100L, date)));
        when(journals.recent(1L, date.minusDays(7), date)).thenReturn(List.of());
        when(promptLoader.version()).thenReturn("v1");
        when(promptLoader.dailySummary()).thenReturn("{context}\n{outputSchema}");
        when(assembler.assemble(any(), any(), any(), any(), any())).thenReturn("context");

        FamilyCoachService service = new FamilyCoachService(
                families,
                members,
                journals,
                summaries,
                suggestions,
                candidates,
                assembler,
                promptLoader,
                () -> true,
                "deepseek-chat",
                ignored -> {
                    throw new IllegalStateException("timeout");
                },
                true,
                Clock.fixed(Instant.parse("2026-06-19T08:00:00Z"), ZoneOffset.UTC));

        assertThatThrownBy(() -> service.generateSummary(1L, date))
                .isInstanceOf(BusinessException.class)
                .hasMessage("调用模型失败: timeout");
        verifyNoInteractions(summaries, suggestions, candidates);
    }

    @Test
    void generateSummaryDoesNotWriteRowsWhenModelOutputCannotBeParsed() {
        FamilyRepository families = mock(FamilyRepository.class);
        MemberRepository members = mock(MemberRepository.class);
        JournalService journals = mock(JournalService.class);
        AiSummaryRepository summaries = mock(AiSummaryRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        CandidateRepository candidates = mock(CandidateRepository.class);
        ContextAssembler assembler = mock(ContextAssembler.class);
        PromptLoader promptLoader = mock(PromptLoader.class);
        LocalDate date = LocalDate.parse("2026-06-19");

        when(families.findById(1L)).thenReturn(Optional.of(family()));
        when(members.findByFamilyId(1L)).thenReturn(List.of());
        when(journals.byDate(1L, date)).thenReturn(List.of(journal(100L, date)));
        when(journals.recent(1L, date.minusDays(7), date)).thenReturn(List.of());
        when(promptLoader.version()).thenReturn("v1");
        when(promptLoader.dailySummary()).thenReturn("{context}\n{outputSchema}");
        when(assembler.assemble(any(), any(), any(), any(), any())).thenReturn("context");

        FamilyCoachService service = new FamilyCoachService(
                families,
                members,
                journals,
                summaries,
                suggestions,
                candidates,
                assembler,
                promptLoader,
                () -> true,
                "deepseek-chat",
                ignored -> "not json",
                true,
                Clock.fixed(Instant.parse("2026-06-19T08:00:00Z"), ZoneOffset.UTC));

        assertThatThrownBy(() -> service.generateSummary(1L, date))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("解析模型输出失败");
        verifyNoInteractions(summaries, suggestions, candidates);
    }

    private static Family family() {
        Instant createdAt = Instant.parse("2026-06-01T00:00:00Z");
        return new Family(1L, "我的家庭", "Asia/Shanghai", createdAt, createdAt);
    }

    private static DailyJournal journal(Long id, LocalDate date) {
        return journal(id, date, true);
    }

    private static DailyJournal journal(Long id, LocalDate date, boolean memoryCandidateAllowed) {
        Instant createdAt = Instant.parse("2026-06-19T01:00:00Z");
        return new DailyJournal(
                id,
                1L,
                null,
                date,
                "今天孩子主动说谢谢",
                List.of(),
                List.of("育儿", "记忆"),
                "happy",
                false,
                "晚饭时主动说谢谢",
                null,
                "normal",
                true,
                memoryCandidateAllowed,
                createdAt,
                createdAt);
    }

    private static AiSummary withId(AiSummary summary, Long id) {
        return new AiSummary(
                summary.id() == null ? id : summary.id(),
                summary.familyId(),
                summary.journalDate(),
                summary.output(),
                summary.modelProvider(),
                summary.modelName(),
                summary.promptVersion(),
                summary.stale(),
                summary.createdAt(),
                summary.updatedAt());
    }

    private static AiSummary summary(Long id, LocalDate date, Instant createdAt, boolean stale) {
        return new AiSummary(
                id,
                1L,
                date,
                new DailySummaryOutput(
                        "旧总结",
                        List.of(),
                        List.of(),
                        new DailySummaryOutput.TomorrowAction("旧行动", null, List.of(), null),
                        List.of(),
                        List.of()),
                "deepseek",
                "deepseek-chat",
                "v1",
                stale,
                createdAt,
                createdAt);
    }

    private static AiSuggestion withId(AiSuggestion suggestion, Long id) {
        return new AiSuggestion(
                suggestion.id() == null ? id : suggestion.id(),
                suggestion.familyId(),
                suggestion.sourceSummaryId(),
                suggestion.forDate(),
                suggestion.title(),
                suggestion.reason(),
                suggestion.steps(),
                suggestion.suggestedWords(),
                suggestion.status(),
                suggestion.feedbackScore(),
                suggestion.feedbackNote(),
                suggestion.createdAt(),
                suggestion.updatedAt());
    }

    private static AiSuggestion suggestion(
            Long id,
            Long sourceSummaryId,
            String status,
            Integer feedbackScore,
            String feedbackNote,
            Instant createdAt) {
        return new AiSuggestion(
                id,
                1L,
                sourceSummaryId,
                LocalDate.parse("2026-06-20"),
                "旧建议",
                "旧理由",
                List.of("旧步骤"),
                "旧话术",
                status,
                feedbackScore,
                feedbackNote,
                createdAt,
                createdAt);
    }

    private static MemoryCandidate withId(MemoryCandidate candidate, Long id) {
        return new MemoryCandidate(
                candidate.id() == null ? id : candidate.id(),
                candidate.familyId(),
                candidate.sourceSummaryId(),
                candidate.journalDate(),
                candidate.sourceJournalIds(),
                candidate.title(),
                candidate.content(),
                candidate.reason(),
                candidate.sensitivityLevel(),
                candidate.status(),
                candidate.createdAt(),
                candidate.updatedAt());
    }

    private static String modelResponse(Long sourceJournalId) {
        return """
                {
                  "summary": "今天整体平稳。",
                  "positiveSignals": ["孩子主动表达感谢"],
                  "attentionPoints": ["继续保持轻量鼓励"],
                  "tomorrowAction": {
                    "title": "继续捕捉一次正向表达",
                    "reason": "及时回应能帮助孩子巩固表达意愿",
                    "steps": ["观察一次孩子主动表达"],
                    "suggestedWords": "谢谢你告诉我，我听见了。"
                  },
                  "memoryCandidates": [
                    {
                      "title": "孩子主动说谢谢",
                      "content": "晚饭时，孩子主动对家人说谢谢。",
                      "reason": "这是语言和关系表达上的成长节点。",
                      "sensitivity": "normal",
                      "sourceJournalIds": [%d]
                    }
                  ],
                  "riskFlags": []
                }
                """.formatted(sourceJournalId);
    }
}
