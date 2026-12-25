package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.journal.AiSuggestion;
import com.familyos.journal.SuggestionRepository;
import com.familyos.memory.CandidateRepository;
import com.familyos.memory.MemoryCandidate;
import com.familyos.shared.web.BusinessException;
import com.familyos.task.FamilyTask;
import com.familyos.task.TaskRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AiSummaryControllerUnitTest {

    @Test
    void getReturnsSummaryViewWithLatestSuggestionForThatSummaryOnly() {
        var coach = mock(FamilyCoachService.class);
        var summaries = mock(AiSummaryRepository.class);
        var suggestions = mock(SuggestionRepository.class);
        var candidates = mock(CandidateRepository.class);
        var families = mock(FamilyRepository.class);
        var tasks = mock(TaskRepository.class);
        var controller = new AiSummaryController(coach, summaries, suggestions, candidates, families, tasks);
        var task = new FamilyTask(50L, 1L, "一起读书", null, null, LocalDate.of(2026, 6, 22), null,
                "pending", "ai_suggestion", 31L, "normal", null, null, Instant.EPOCH, Instant.EPOCH);
        when(tasks.findByFamilyIdAndSource(1L, "ai_suggestion", 31L)).thenReturn(Optional.of(task));
        LocalDate date = LocalDate.of(2026, 6, 21);
        AiSummary summary = summary(date);
        AiSuggestion older = suggestion(30L, 10L, "pending", null, null, Instant.parse("2026-06-21T01:00:00Z"));
        AiSuggestion latest = suggestion(31L, 10L, "pending", null, null, Instant.parse("2026-06-21T02:00:00Z"));
        MemoryCandidate pendingCandidate = candidate("pending");

        when(families.single()).thenReturn(family());
        when(summaries.findByFamilyIdAndJournalDate(1L, date)).thenReturn(Optional.of(summary));
        when(suggestions.findBySourceSummaryId(10L)).thenReturn(List.of(older, latest));
        when(candidates.findBySourceSummaryIdAndStatus(10L, "pending")).thenReturn(List.of(pendingCandidate));

        AiSummaryController.SummaryView view = controller.get(date);

        assertThat(view.journalDate()).isEqualTo(date);
        assertThat(view.summary()).isEqualTo(summary.output());
        assertThat(view.meta()).isNotNull();
        assertThat(view.meta().id()).isEqualTo(10L);
        assertThat(view.stale()).isFalse();
        assertThat(view.suggestion()).isEqualTo(latest);
        assertThat(view.sourceTaskStatus()).isEqualTo("pending");
        assertThat(view.candidates()).containsExactly(pendingCandidate);
        verify(suggestions, never()).findFirstByFamilyIdAndForDateOrderByCreatedAtDesc(1L, date.plusDays(1));
    }

    @Test
    void getReturnsEmptyViewWhenSummaryDoesNotExist() {
        var coach = mock(FamilyCoachService.class);
        var summaries = mock(AiSummaryRepository.class);
        var suggestions = mock(SuggestionRepository.class);
        var candidates = mock(CandidateRepository.class);
        var families = mock(FamilyRepository.class);
        var controller = new AiSummaryController(coach, summaries, suggestions, candidates, families, mock(TaskRepository.class));
        LocalDate date = LocalDate.of(2026, 6, 21);

        when(families.single()).thenReturn(family());
        when(summaries.findByFamilyIdAndJournalDate(1L, date)).thenReturn(Optional.empty());

        AiSummaryController.SummaryView view = controller.get(date);

        assertThat(view.journalDate()).isEqualTo(date);
        assertThat(view.summary()).isNull();
        assertThat(view.meta()).isNull();
        assertThat(view.stale()).isFalse();
        assertThat(view.suggestion()).isNull();
        assertThat(view.candidates()).isEmpty();
        verifyNoInteractions(suggestions, candidates);
    }

    @Test
    void generateRejectsEmptyBody() {
        FamilyCoachService coach = mock(FamilyCoachService.class);
        FamilyRepository families = mock(FamilyRepository.class);
        AiSummaryController controller = new AiSummaryController(
                coach,
                mock(AiSummaryRepository.class),
                mock(SuggestionRepository.class),
                mock(CandidateRepository.class),
                families,
                mock(TaskRepository.class));

        assertThatThrownBy(() -> controller.generate(null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("journal_date 不能为空");
        verify(families, never()).single();
    }

    @Test
    void generateRejectsMissingDate() {
        FamilyCoachService coach = mock(FamilyCoachService.class);
        FamilyRepository families = mock(FamilyRepository.class);
        AiSummaryController controller = new AiSummaryController(
                coach,
                mock(AiSummaryRepository.class),
                mock(SuggestionRepository.class),
                mock(CandidateRepository.class),
                families,
                mock(TaskRepository.class));

        assertThatThrownBy(() -> controller.generate(new AiSummaryController.SummaryRequest(null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("journal_date 不能为空");
        verify(families, never()).single();
    }

    @Test
    void deleteRejectsWhenSummaryHasProcessedCandidates() {
        var coach = mock(FamilyCoachService.class);
        var summaries = mock(AiSummaryRepository.class);
        var suggestions = mock(SuggestionRepository.class);
        var candidates = mock(CandidateRepository.class);
        var families = mock(FamilyRepository.class);
        var controller = new AiSummaryController(coach, summaries, suggestions, candidates, families, mock(TaskRepository.class));
        LocalDate date = LocalDate.of(2026, 6, 21);
        AiSummary summary = summary(date);

        when(families.single()).thenReturn(family());
        when(summaries.findByFamilyIdAndJournalDate(1L, date)).thenReturn(Optional.of(summary));
        when(candidates.findBySourceSummaryIdAndStatus(10L, "confirmed"))
                .thenReturn(List.of(candidate("confirmed")));

        assertThatThrownBy(() -> controller.delete(date))
                .isInstanceOf(BusinessException.class)
                .hasMessage("当天总结已有候选处理记录，不能删除");
        verify(suggestions, never()).deleteBySourceSummaryId(10L);
        verify(candidates, never()).deletePendingBySourceSummaryId(10L);
        verify(summaries, never()).deleteById(10L);
    }

    @Test
    void deleteRemovesSuggestionPendingCandidatesAndSummaryWhenSafe() {
        var coach = mock(FamilyCoachService.class);
        var summaries = mock(AiSummaryRepository.class);
        var suggestions = mock(SuggestionRepository.class);
        var candidates = mock(CandidateRepository.class);
        var families = mock(FamilyRepository.class);
        var controller = new AiSummaryController(coach, summaries, suggestions, candidates, families, mock(TaskRepository.class));
        LocalDate date = LocalDate.of(2026, 6, 21);
        AiSummary summary = summary(date);

        when(families.single()).thenReturn(family());
        when(summaries.findByFamilyIdAndJournalDate(1L, date)).thenReturn(Optional.of(summary));
        when(candidates.findBySourceSummaryIdAndStatus(10L, "confirmed")).thenReturn(List.of());
        when(candidates.findBySourceSummaryIdAndStatus(10L, "rejected")).thenReturn(List.of());
        when(suggestions.findBySourceSummaryId(10L)).thenReturn(List.of(suggestion("pending", null, null)));

        controller.delete(date);

        verify(suggestions).deleteBySourceSummaryId(10L);
        verify(candidates).deletePendingBySourceSummaryId(10L);
        verify(summaries).deleteById(10L);
    }

    @Test
    void deleteRejectsWhenSummaryHasSuggestionFeedback() {
        var coach = mock(FamilyCoachService.class);
        var summaries = mock(AiSummaryRepository.class);
        var suggestions = mock(SuggestionRepository.class);
        var candidates = mock(CandidateRepository.class);
        var families = mock(FamilyRepository.class);
        var controller = new AiSummaryController(coach, summaries, suggestions, candidates, families, mock(TaskRepository.class));
        LocalDate date = LocalDate.of(2026, 6, 21);
        AiSummary summary = summary(date);

        when(families.single()).thenReturn(family());
        when(summaries.findByFamilyIdAndJournalDate(1L, date)).thenReturn(Optional.of(summary));
        when(candidates.findBySourceSummaryIdAndStatus(10L, "confirmed")).thenReturn(List.of());
        when(candidates.findBySourceSummaryIdAndStatus(10L, "rejected")).thenReturn(List.of());
        when(suggestions.findBySourceSummaryId(10L)).thenReturn(List.of(suggestion("done", 4, "执行过")));

        assertThatThrownBy(() -> controller.delete(date))
                .isInstanceOf(BusinessException.class)
                .hasMessage("当天总结已有建议反馈，不能删除");
        verify(suggestions, never()).deleteBySourceSummaryId(10L);
        verify(candidates, never()).deletePendingBySourceSummaryId(10L);
        verify(summaries, never()).deleteById(10L);
    }

    @Test
    void deleteDoesNothingWhenSummaryDoesNotExist() {
        var coach = mock(FamilyCoachService.class);
        var summaries = mock(AiSummaryRepository.class);
        var suggestions = mock(SuggestionRepository.class);
        var candidates = mock(CandidateRepository.class);
        var families = mock(FamilyRepository.class);
        var controller = new AiSummaryController(coach, summaries, suggestions, candidates, families, mock(TaskRepository.class));
        LocalDate date = LocalDate.of(2026, 6, 21);

        when(families.single()).thenReturn(family());
        when(summaries.findByFamilyIdAndJournalDate(1L, date)).thenReturn(Optional.empty());

        controller.delete(date);

        verifyNoInteractions(suggestions);
        verify(candidates, never()).deletePendingBySourceSummaryId(10L);
        verify(summaries, never()).deleteById(10L);
    }

    private static Family family() {
        Instant now = Instant.parse("2026-06-21T00:00:00Z");
        return new Family(1L, "我的家庭", "Asia/Shanghai", now, now);
    }

    private static AiSummary summary(LocalDate date) {
        Instant now = Instant.parse("2026-06-21T00:00:00Z");
        DailySummaryOutput output = new DailySummaryOutput(
                "总结",
                List.of(),
                List.of(),
                new DailySummaryOutput.TomorrowAction("行动", null, List.of(), null),
                List.of(),
                List.of());
        return new AiSummary(10L, 1L, date, output, "deepseek", "deepseek-chat", "v1", false, now, now);
    }

    private static MemoryCandidate candidate(String status) {
        Instant now = Instant.parse("2026-06-21T00:00:00Z");
        return new MemoryCandidate(20L, 1L, 10L, LocalDate.of(2026, 6, 21),
                List.of(100L), "候选", "内容", null, "normal", status, now, now);
    }

    private static AiSuggestion suggestion(String status, Integer feedbackScore, String feedbackNote) {
        return suggestion(30L, 10L, status, feedbackScore, feedbackNote, Instant.parse("2026-06-21T00:00:00Z"));
    }

    private static AiSuggestion suggestion(
            Long id,
            Long sourceSummaryId,
            String status,
            Integer feedbackScore,
            String feedbackNote,
            Instant createdAt) {
        Instant now = Instant.parse("2026-06-21T00:00:00Z");
        return new AiSuggestion(id, 1L, sourceSummaryId, LocalDate.of(2026, 6, 22),
                "建议", "理由", List.of("步骤"), "话术", status, feedbackScore, feedbackNote, createdAt, now);
    }
}
