package com.familyos.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.child.ChildReviewRepository;
import com.familyos.child.ChildRegulationReview;
import com.familyos.child.ChildRegulationReviewRepository;
import com.familyos.child.ChildWeeklyReviewRepository;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.journal.AiSuggestion;
import com.familyos.journal.SuggestionRepository;
import com.familyos.shared.web.BusinessException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TaskServiceUnitTest {

    @Test
    void createManualTaskNormalizesInputAndUsesInjectedClock() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(2L), familyRepository(), mock(SuggestionRepository.class));
        when(tasks.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));

        FamilyTask created = service.create(1L, new TaskRequest(
                "  睡前收玩具  ",
                "  先收积木，再刷牙  ",
                2L,
                LocalDate.parse("2026-07-03"),
                LocalTime.parse("20:00"),
                null,
                null,
                null));

        assertThat(created.title()).isEqualTo("睡前收玩具");
        assertThat(created.description()).isEqualTo("先收积木，再刷牙");
        assertThat(created.assignedMemberId()).isEqualTo(2L);
        assertThat(created.status()).isEqualTo("pending");
        assertThat(created.sourceType()).isEqualTo("manual");
        assertThat(created.sourceId()).isNull();
        assertThat(created.sensitivityLevel()).isEqualTo("normal");
        assertThat(created.createdAt()).isEqualTo(Instant.parse("2026-07-02T16:30:00Z"));
        assertThat(created.updatedAt()).isEqualTo(Instant.parse("2026-07-02T16:30:00Z"));
    }

    @Test
    void createRejectsInvalidInputAndMemberReference() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(2L), familyRepository(), mock(SuggestionRepository.class));

        assertThatThrownBy(() -> service.create(1L, new TaskRequest(
                " ", null, null, null, null, "manual", null, "normal")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("任务标题不能为空");
        assertThatThrownBy(() -> service.create(1L, new TaskRequest(
                "任务", null, 99L, null, null, "manual", null, "normal")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("负责成员不属于当前家庭");
        verify(tasks, never()).insert(any());
    }

    @Test
    void listTodayScopeUsesFamilyTimezone() {
        TaskRepository tasks = mock(TaskRepository.class);
        FamilyRepository families = familyRepository();
        TaskService service = service(tasks, members(), families, mock(SuggestionRepository.class));
        when(tasks.findTodayPending(1L, LocalDate.parse("2026-07-03"))).thenReturn(List.of());

        List<FamilyTask> result = service.list(1L, " today ", null, null);

        assertThat(result).isEmpty();
        verify(tasks).findTodayPending(1L, LocalDate.parse("2026-07-03"));
    }

    @Test
    void completeRequiresFeedback() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));

        assertThatThrownBy(() -> service.complete(1L, 10L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("完成或跳过任务时必须选择有用度");
        assertThatThrownBy(() -> service.complete(1L, 10L, new TaskFeedbackRequest(6, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("有用度必须在 1-5 之间");
        verify(tasks, never()).update(any());
    }

    @Test
    void completeSyncsSourceSuggestionInSameServiceOperation() {
        TaskRepository tasks = mock(TaskRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), suggestions);
        FamilyTask existing = task("pending", "ai_suggestion", 30L);
        AiSuggestion source = suggestion(30L);
        ArgumentCaptor<AiSuggestion> suggestionCaptor = ArgumentCaptor.forClass(AiSuggestion.class);

        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(existing));
        when(tasks.update(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(suggestions.findById(30L)).thenReturn(Optional.of(source));
        when(suggestions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        FamilyTask completed = service.complete(1L, 10L, new TaskFeedbackRequest(4, "  有帮助  "));

        assertThat(completed.status()).isEqualTo("done");
        assertThat(completed.feedbackScore()).isEqualTo(4);
        assertThat(completed.feedbackNote()).isEqualTo("有帮助");
        assertThat(completed.updatedAt()).isEqualTo(Instant.parse("2026-07-02T16:30:00Z"));
        verify(suggestions).save(suggestionCaptor.capture());
        AiSuggestion updatedSuggestion = suggestionCaptor.getValue();
        assertThat(updatedSuggestion.status()).isEqualTo("done");
        assertThat(updatedSuggestion.feedbackScore()).isEqualTo(4);
        assertThat(updatedSuggestion.feedbackNote()).isEqualTo("有帮助");
        assertThat(updatedSuggestion.updatedAt()).isEqualTo(Instant.parse("2026-07-02T16:30:00Z"));
    }

    @Test
    void skipSyncsSourceSuggestionStatus() {
        TaskRepository tasks = mock(TaskRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), suggestions);
        ArgumentCaptor<AiSuggestion> suggestionCaptor = ArgumentCaptor.forClass(AiSuggestion.class);

        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(task("pending", "ai_suggestion", 30L)));
        when(tasks.update(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(suggestions.findById(30L)).thenReturn(Optional.of(suggestion(30L)));
        when(suggestions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        FamilyTask skipped = service.skip(1L, 10L, new TaskFeedbackRequest(2, "今天不适合"));

        assertThat(skipped.status()).isEqualTo("skipped");
        verify(suggestions).save(suggestionCaptor.capture());
        assertThat(suggestionCaptor.getValue().status()).isEqualTo("skipped");
        assertThat(suggestionCaptor.getValue().feedbackScore()).isEqualTo(2);
    }

    @Test
    void skipRejectsMissingSourceSuggestionAndDoesNotSilentlyUpdateTask() {
        TaskRepository tasks = mock(TaskRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), suggestions);

        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(task("pending", "ai_suggestion", 30L)));
        when(suggestions.findById(30L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.skip(1L, 10L, new TaskFeedbackRequest(2, "不适合")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("来源建议不存在");
        verify(tasks, never()).update(any());
    }

    @Test
    void createAiSuggestionTaskRejectsDuplicateSource() {
        TaskRepository tasks = mock(TaskRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), suggestions);

        when(suggestions.findById(30L)).thenReturn(Optional.of(suggestion(30L)));
        when(tasks.findByFamilyIdAndSource(1L, "ai_suggestion", 30L))
                .thenReturn(Optional.of(task("pending", "ai_suggestion", 30L)));

        assertThatThrownBy(() -> service.create(1L, new TaskRequest(
                "行动", null, null, null, null, "ai_suggestion", 30L, "normal")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("这条建议已转为任务");
        verify(tasks, never()).insert(any());
    }

    @Test
    void archiveDoesNotRequireFeedback() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));

        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(task("pending", "manual", null)));
        when(tasks.update(any())).thenAnswer(invocation -> invocation.getArgument(0));

        FamilyTask archived = service.archive(1L, 10L);

        assertThat(archived.status()).isEqualTo("archived");
        assertThat(archived.feedbackScore()).isNull();
    }

    @Test
    void createRegulationReviewTaskAttachesConfirmedReview() {
        TaskRepository tasks = mock(TaskRepository.class);
        ChildRegulationReviewRepository regulationReviews = mock(ChildRegulationReviewRepository.class);
        TaskService service = new TaskService(
                tasks, members(), familyRepository(), mock(SuggestionRepository.class), mock(ChildReviewRepository.class),
                mock(ChildWeeklyReviewRepository.class), regulationReviews, fixedClock());
        ChildRegulationReview review = new ChildRegulationReview(
                31L, 1L, 2L, LocalDate.parse("2026-07-01"), LocalDate.parse("2026-07-03"), List.of(8L), List.of(),
                new com.familyos.child.ChildRegulationEvidenceCoverage(1, 0, 0, List.of("证据不足")), List.of("事实"), List.of(),
                "我在这里", "现在不可以", "抱一抱", "观察恢复", null, 0.5, null, Instant.EPOCH, Instant.EPOCH);
        when(regulationReviews.findByIdAndFamilyId(31L, 1L)).thenReturn(Optional.of(review));
        when(tasks.findByFamilyIdAndSource(1L, "child_regulation_review", 31L)).thenReturn(Optional.empty());
        when(tasks.insert(any())).thenAnswer(invocation -> {
            FamilyTask pending = invocation.getArgument(0);
            return new FamilyTask(44L, pending.familyId(), pending.title(), pending.description(), pending.assignedMemberId(),
                    pending.dueDate(), pending.dueTime(), pending.status(), pending.sourceType(), pending.sourceId(),
                    pending.sensitivityLevel(), pending.feedbackScore(), pending.feedbackNote(), pending.createdAt(), pending.updatedAt());
        });

        FamilyTask task = service.create(1L, new TaskRequest(
                "下次先连接", null, null, null, null, "child_regulation_review", 31L, "normal"));

        assertThat(task.sourceType()).isEqualTo("child_regulation_review");
        verify(regulationReviews).attachTask(1L, 31L, 44L);
    }

    private static TaskService service(
            TaskRepository tasks,
            MemberRepository members,
            FamilyRepository families,
            SuggestionRepository suggestions) {
        return new TaskService(
                tasks,
                members,
                families,
                suggestions,
                mock(ChildReviewRepository.class),
                mock(ChildWeeklyReviewRepository.class),
                fixedClock());
    }

    private static MemberRepository members(Long... ids) {
        MemberRepository members = mock(MemberRepository.class);
        when(members.findByFamilyId(1L)).thenReturn(List.of(ids).stream()
                .map(id -> new Member(id, 1L, "成员" + id, "other", null, null, Instant.EPOCH, Instant.EPOCH))
                .toList());
        return members;
    }

    private static FamilyRepository familyRepository() {
        FamilyRepository families = mock(FamilyRepository.class);
        Family family = new Family(
                1L,
                "我的家庭",
                "Asia/Shanghai",
                Instant.parse("2026-07-01T00:00:00Z"),
                Instant.parse("2026-07-01T00:00:00Z"));
        when(families.findById(1L)).thenReturn(Optional.of(family));
        return families;
    }

    private static FamilyTask task(String status, String sourceType, Long sourceId) {
        Instant createdAt = Instant.parse("2026-07-01T00:00:00Z");
        return new FamilyTask(
                10L,
                1L,
                "睡前流程",
                "提前收玩具",
                null,
                LocalDate.parse("2026-07-03"),
                LocalTime.parse("20:00"),
                status,
                sourceType,
                sourceId,
                "normal",
                null,
                null,
                createdAt,
                createdAt);
    }

    private static AiSuggestion suggestion(Long id) {
        Instant createdAt = Instant.parse("2026-07-01T00:00:00Z");
        return new AiSuggestion(
                id,
                1L,
                20L,
                LocalDate.parse("2026-07-03"),
                "明日行动",
                "理由",
                List.of("步骤"),
                "可以这样说",
                "pending",
                null,
                null,
                createdAt,
                createdAt);
    }

    private static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-07-02T16:30:00Z"), ZoneOffset.UTC);
    }
}
