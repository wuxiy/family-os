package com.familyos.child;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.journal.DailyJournal;
import com.familyos.journal.JournalRepository;
import com.familyos.journal.JournalService;
import com.familyos.shared.web.BusinessException;
import com.familyos.task.TaskRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChildRegulationServiceUnitTest {

    @Test
    void draftExcludesJournalWithoutAiPermission() {
        ChildRegulationEpisodeRepository episodes = mock(ChildRegulationEpisodeRepository.class);
        JournalRepository journals = mock(JournalRepository.class);
        ChildRegulationService service = service(episodes, journals);
        ChildRegulationEpisode episode = episode(10L, 101L, "medium");
        when(episodes.findByFamilyAndChildWithin(1L, 2L, LocalDate.parse("2026-07-10"), LocalDate.parse("2026-07-23")))
                .thenReturn(List.of(episode));
        when(journals.findById(101L)).thenReturn(Optional.of(journal(101L, false, "normal")));

        assertThatThrownBy(() -> service.draftReview(1L, new ChildRegulationReviewDraftRequest(2L, 14)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("没有可用于 AI 共调复盘的事件记录");
    }

    @Test
    void fakeDraftKeepsEvidenceGapAndUsesNeutralSupportForHighIntensity() {
        ChildRegulationEpisodeRepository episodes = mock(ChildRegulationEpisodeRepository.class);
        JournalRepository journals = mock(JournalRepository.class);
        ChildRegulationService service = service(episodes, journals);
        ChildRegulationEpisode episode = episode(10L, 101L, "high");
        when(episodes.findByFamilyAndChildWithin(1L, 2L, LocalDate.parse("2026-07-10"), LocalDate.parse("2026-07-23")))
                .thenReturn(List.of(episode));
        when(journals.findById(101L)).thenReturn(Optional.of(journal(101L, true, "normal")));
        TaskRepository tasks = taskRepository(service);
        when(tasks.findChildRegulationFeedbackByChildWithin(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(2L), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());

        ChildRegulationReviewDraft draft = service.draftReview(1L, new ChildRegulationReviewDraftRequest(2L, 14));

        assertThat(draft.missingEvidence()).contains("可用于 AI 的情绪事件不足 2 次", "还没有已完成或跳过的共调行动反馈");
        assertThat(draft.supportNote()).contains("考虑咨询合格的专业支持");
        assertThat(draft.connectionScript()).doesNotContain("诊断");
    }

    private static ChildRegulationService service(ChildRegulationEpisodeRepository episodes, JournalRepository journals) {
        FamilyRepository families = mock(FamilyRepository.class);
        when(families.findById(1L)).thenReturn(Optional.of(new Family(1L, "我的家庭", "Asia/Shanghai", Instant.EPOCH, Instant.EPOCH)));
        MemberRepository members = mock(MemberRepository.class);
        when(members.findByFamilyId(1L)).thenReturn(List.of(new Member(2L, 1L, "孩子", "child", null, null, Instant.EPOCH, Instant.EPOCH)));
        TaskRepository tasks = mock(TaskRepository.class);
        return new TestableChildRegulationService(episodes, mock(ChildRegulationReviewRepository.class), mock(JournalService.class),
                journals, tasks, members, families, mock(PromptLoader.class), Clock.fixed(Instant.parse("2026-07-23T12:00:00Z"), ZoneOffset.UTC));
    }

    private static TaskRepository taskRepository(ChildRegulationService service) {
        return ((TestableChildRegulationService) service).tasks;
    }

    private static ChildRegulationEpisode episode(Long id, Long journalId, String intensity) {
        return new ChildRegulationEpisode(id, 1L, 2L, journalId, LocalDate.parse("2026-07-20"), "离开游乐场", List.of("哭"),
                "陪着", "现在要走", null, null, intensity, Instant.EPOCH, Instant.EPOCH);
    }

    private static DailyJournal journal(Long id, boolean aiAllowed, String sensitivity) {
        return new DailyJournal(id, 1L, null, LocalDate.parse("2026-07-20"), "孩子哭了", List.of(2L), List.of("育儿"), "anxious", true,
                null, null, sensitivity, aiAllowed, false, Instant.EPOCH, Instant.EPOCH);
    }

    private static final class TestableChildRegulationService extends ChildRegulationService {
        private final TaskRepository tasks;

        private TestableChildRegulationService(
                ChildRegulationEpisodeRepository episodes, ChildRegulationReviewRepository reviews, JournalService journalService,
                JournalRepository journals, TaskRepository tasks, MemberRepository members, FamilyRepository families,
                PromptLoader promptLoader, Clock clock) {
            super(episodes, reviews, journalService, journals, tasks, members, families, promptLoader, () -> true, true, true, prompt -> "{}", clock);
            this.tasks = tasks;
        }
    }
}
