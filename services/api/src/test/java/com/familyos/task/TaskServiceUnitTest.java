package com.familyos.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.child.ChildReviewRepository;
import com.familyos.child.ChildDecisionService;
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
import java.util.UUID;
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
        when(tasks.finishFromPending(any())).thenAnswer(invocation -> Optional.of(invocation.getArgument(0)));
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
        when(tasks.finishFromPending(any())).thenAnswer(invocation -> Optional.of(invocation.getArgument(0)));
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

    @Test
    void repeatedDecisionConfirmationReturnsExistingTaskWithoutCreatingDuplicate() {
        TaskRepository tasks = mock(TaskRepository.class);
        ChildDecisionService childDecisions = mock(ChildDecisionService.class);
        TaskService service = new TaskService(
                tasks, members(), familyRepository(), mock(SuggestionRepository.class), mock(ChildReviewRepository.class),
                mock(ChildWeeklyReviewRepository.class), mock(ChildRegulationReviewRepository.class), childDecisions, fixedClock(), null);
        String key = "b74f69a9-6d9d-41fc-a23f-1c0b6f66996b";
        TaskDecisionContext context = new TaskDecisionContext(key, 2L, "收玩具", "continue", null, null, null);
        FamilyTask existing = task("pending", "ai_inbox", null);
        when(childDecisions.claimConfirmation(1L, context))
                .thenReturn(new ChildDecisionService.DecisionClaim(50L, 10L, key));
        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(existing));

        FamilyTask result = service.create(1L, new TaskRequest(
                "再次确认", null, null, null, null, "ai_inbox", null, "private", context));

        assertThat(result.id()).isEqualTo(10L);
        verify(tasks, never()).insert(any());
    }

    @Test
    void repeatedActionDraftConfirmationReturnsExistingTask() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));
        UUID draftKey = UUID.fromString("4fae9b94-89de-4fe4-9467-07b5b0cc32be");
        FamilyTask existing = task("pending", "ai_inbox", null);
        when(tasks.findByFamilyIdAndSourceDraftKey(1L, draftKey)).thenReturn(Optional.of(existing));

        FamilyTask result = service.create(1L, new TaskRequest(
                "提醒联系奶奶",
                null,
                null,
                null,
                null,
                "ai_inbox",
                null,
                "normal",
                draftKey,
                null));

        assertThat(result).isSameAs(existing);
        verify(tasks, never()).insert(any());
    }

    @Test
    void completeStoresStructuredChildAndParentOutcome() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));
        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(task("pending", "manual", null)));
        when(tasks.finishFromPending(any())).thenAnswer(invocation -> Optional.of(invocation.getArgument(0)));
        TaskOutcomeFeedback outcome = new TaskOutcomeFeedback(
                "partly_helpful", "mixed", "needs_adjustment", "timing", "恢复快了一点");

        FamilyTask result = service.complete(1L, 10L, new TaskFeedbackRequest(null, "恢复快了一点", outcome));

        assertThat(result.feedbackScore()).isEqualTo(3);
        assertThat(result.outcomeFeedback()).isEqualTo(outcome);
        assertThat(result.outcomeFeedback().childResponse()).isEqualTo("mixed");
        assertThat(result.outcomeFeedback().parentJudgment()).isEqualTo("needs_adjustment");
    }

    @Test
    void skipKeepsEffectUnknownAndRequiresNotExecutedReason() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));
        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(task("pending", "manual", null)));
        when(tasks.finishFromPending(any())).thenAnswer(invocation -> Optional.of(invocation.getArgument(0)));
        TaskOutcomeFeedback outcome = new TaskOutcomeFeedback(null, null, null, "not_executed", "回家太晚");

        FamilyTask result = service.skip(1L, 10L, new TaskFeedbackRequest(null, "回家太晚", outcome));

        assertThat(result.status()).isEqualTo("skipped");
        assertThat(result.feedbackScore()).isNull();
        assertThat(result.outcomeFeedback().helpfulness()).isNull();
        assertThat(result.outcomeFeedback().adjustmentReason()).isEqualTo("not_executed");
    }

    @Test
    void repeatedCompleteIsIdempotentAndKeepsOriginalFeedback() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));
        FamilyTask done = finishedTask("done", 4, "第一次的反馈");
        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(done));

        FamilyTask result = service.complete(1L, 10L, new TaskFeedbackRequest(2, "第二次的反馈"));

        assertThat(result).isSameAs(done);
        assertThat(result.feedbackScore()).isEqualTo(4);
        assertThat(result.feedbackNote()).isEqualTo("第一次的反馈");
        verify(tasks, never()).finishFromPending(any());
        verify(tasks, never()).update(any());
    }

    @Test
    void repeatedSkipIsIdempotent() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));
        FamilyTask skipped = finishedTask("skipped", null, null);
        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(skipped));

        FamilyTask result = service.skip(1L, 10L, new TaskFeedbackRequest(1, "再跳一次"));

        assertThat(result).isSameAs(skipped);
        verify(tasks, never()).finishFromPending(any());
    }

    @Test
    void completeAfterSkipConflicts() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));
        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(finishedTask("skipped", null, null)));

        assertThatThrownBy(() -> service.complete(1L, 10L, new TaskFeedbackRequest(4, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("任务已跳过，不能改为完成");
        verify(tasks, never()).finishFromPending(any());
    }

    @Test
    void skipAfterDoneConflicts() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));
        when(tasks.findByIdAndFamilyId(10L, 1L)).thenReturn(Optional.of(finishedTask("done", 5, null)));

        assertThatThrownBy(() -> service.skip(1L, 10L, new TaskFeedbackRequest(1, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("任务已完成，不能改为跳过");
        verify(tasks, never()).finishFromPending(any());
    }

    @Test
    void concurrentTerminalMissFallsBackToCurrentState() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));
        // CAS 未命中 + 当前已是同终态 → 幂等返回，不覆盖、不重复记事件
        when(tasks.findByIdAndFamilyId(10L, 1L))
                .thenReturn(Optional.of(task("pending", "manual", null)))
                .thenReturn(Optional.of(finishedTask("done", 4, "赢家反馈")));
        when(tasks.finishFromPending(any())).thenReturn(Optional.empty());

        FamilyTask result = service.complete(1L, 10L, new TaskFeedbackRequest(2, "输家的反馈"));

        assertThat(result.feedbackScore()).isEqualTo(4);
        assertThat(result.feedbackNote()).isEqualTo("赢家反馈");
    }

    @Test
    void concurrentTerminalMissWithOppositeStateConflicts() {
        TaskRepository tasks = mock(TaskRepository.class);
        TaskService service = service(tasks, members(), familyRepository(), mock(SuggestionRepository.class));
        when(tasks.findByIdAndFamilyId(10L, 1L))
                .thenReturn(Optional.of(task("pending", "manual", null)))
                .thenReturn(Optional.of(finishedTask("skipped", null, null)));
        when(tasks.finishFromPending(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.complete(1L, 10L, new TaskFeedbackRequest(4, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("任务状态已被并发修改，请刷新后重试");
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

    private static FamilyTask finishedTask(String status, Integer feedbackScore, String feedbackNote) {
        FamilyTask pending = task(status, "manual", null);
        return new FamilyTask(
                pending.id(),
                pending.familyId(),
                pending.title(),
                pending.description(),
                pending.assignedMemberId(),
                pending.dueDate(),
                pending.dueTime(),
                status,
                pending.sourceType(),
                pending.sourceId(),
                pending.sensitivityLevel(),
                feedbackScore,
                feedbackNote,
                pending.outcomeFeedback(),
                pending.createdAt(),
                pending.createdAt());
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
