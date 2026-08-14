package com.familyos.child;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.ai.AiStructuredCall;
import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.memory.MemoryRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.task.FamilyTask;
import com.familyos.task.TaskDecisionContext;
import com.familyos.task.TaskOutcomeFeedback;
import com.familyos.task.TaskRepository;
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

class ChildDecisionServiceUnitTest {

    @Test
    void contextRanksRelatedPlaybookAndKeepsSourcesWithinChild() {
        Fixtures fixtures = fixtures();
        ChildGrowthTopic topic = topic(10L, 2L, "玩具收纳");
        when(fixtures.topics.findByFamilyId(1L, "active")).thenReturn(List.of(topic));
        when(fixtures.playbooks.findActiveByFamilyId(1L)).thenReturn(List.of(
                playbook(20L, 10L, "收玩具时先连接", List.of("先说还有两分钟", "一起放前三件")),
                playbook(21L, 99L, "不属于孩子的记录", List.of("不应返回"))));
        when(fixtures.rules.findRecentByFamily(1L, 40)).thenReturn(List.of());
        when(fixtures.regulations.findRecentByFamilyAndChild(1L, 2L, 20)).thenReturn(List.of());
        when(fixtures.memories.findByFamilyIdOrderByOccurredDateDesc(1L)).thenReturn(List.of());
        when(fixtures.tasks.findCompleted(1L)).thenReturn(List.of());

        ChildDecisionContext result = fixtures.service.context(1L, new ChildDecisionContextRequest(2L, "收玩具时又哭了"));

        assertThat(result.sources()).hasSize(1);
        assertThat(result.sources().getFirst().sourceId()).isEqualTo(20L);
        assertThat(result.sources().getFirst().matchedReason()).contains("关键词");
    }

    @Test
    void fakeDraftProducesConfirmableAiInboxTaskDraft() {
        Fixtures fixtures = fixtures();
        when(fixtures.topics.findByFamilyId(1L, "active")).thenReturn(List.of(topic(10L, 2L, "玩具收纳")));
        when(fixtures.playbooks.findActiveByFamilyId(1L)).thenReturn(List.of(
                playbook(20L, 10L, "收玩具时先连接", List.of("先说还有两分钟", "一起放前三件"))));
        when(fixtures.rules.findRecentByFamily(1L, 40)).thenReturn(List.of());
        when(fixtures.regulations.findRecentByFamilyAndChild(1L, 2L, 20)).thenReturn(List.of());
        when(fixtures.memories.findByFamilyIdOrderByOccurredDateDesc(1L)).thenReturn(List.of());
        when(fixtures.tasks.findCompleted(1L)).thenReturn(List.of());

        ChildDecisionDraft result = fixtures.service.draft(1L, new ChildDecisionDraftRequest(2L, "收玩具"));

        assertThat(result.sources()).hasSize(1);
        assertThat(result.taskDraft().sourceType()).isEqualTo("ai_inbox");
        assertThat(result.taskDraft().sourceId()).isNull();
        assertThat(result.taskDraft().dueDate()).isEqualTo(LocalDate.of(2026, 7, 24));
        assertThat(result.taskDraft().title()).contains("收玩具");
        assertThat(result.taskDraft().decisionContext()).isNotNull();
        assertThat(result.taskDraft().decisionContext().decisionMode()).isEqualTo("continue");
    }

    @Test
    void contextReturnsAtMostThreeReplayableActionsAndKeepsSkippedDistinctFromIneffective() {
        Fixtures fixtures = fixtures();
        when(fixtures.topics.findByFamilyId(1L, "active")).thenReturn(List.of());
        when(fixtures.playbooks.findActiveByFamilyId(1L)).thenReturn(List.of());
        when(fixtures.rules.findRecentByFamily(1L, 40)).thenReturn(List.of());
        when(fixtures.regulations.findRecentByFamilyAndChild(1L, 2L, 20)).thenReturn(List.of());
        when(fixtures.memories.findByFamilyIdOrderByOccurredDateDesc(1L)).thenReturn(List.of());
        when(fixtures.tasks.findCompleted(1L)).thenReturn(List.of());
        List<ChildDecisionSession> sessions = List.of(
                session(51L, 101L, "收玩具又哭了"),
                session(52L, 102L, "收玩具时抗拒"),
                session(53L, 103L, "收玩具转换"),
                session(54L, 104L, "收玩具前提醒"));
        when(fixtures.sessions.findRecentConfirmed(1L, 2L, 30)).thenReturn(sessions);
        when(fixtures.tasks.findByIdAndFamilyId(101L, 1L)).thenReturn(Optional.of(
                replayTask(101L, "done", new TaskOutcomeFeedback("helpful", "positive", "sustainable", null, "恢复更快"))));
        when(fixtures.tasks.findByIdAndFamilyId(102L, 1L)).thenReturn(Optional.of(
                replayTask(102L, "skipped", new TaskOutcomeFeedback(null, null, null, "not_executed", "回家太晚"))));
        when(fixtures.tasks.findByIdAndFamilyId(103L, 1L)).thenReturn(Optional.of(replayTask(103L, "done", null)));
        when(fixtures.tasks.findByIdAndFamilyId(104L, 1L)).thenReturn(Optional.of(replayTask(104L, "pending", null)));

        ChildDecisionContext result = fixtures.service.context(1L, new ChildDecisionContextRequest(2L, "收玩具"));

        assertThat(result.previousDecisions()).hasSize(3);
        ChildDecisionReplay skipped = result.previousDecisions().stream()
                .filter(item -> "skipped".equals(item.actionStatus()))
                .findFirst()
                .orElseThrow();
        assertThat(skipped.outcomeFeedback().helpfulness()).isNull();
        assertThat(skipped.outcomeFeedback().adjustmentReason()).isEqualTo("not_executed");
    }

    @Test
    void confirmationUsesServerTrackedDraftAndRebuildsSourceSnapshot() {
        Fixtures fixtures = fixtures();
        when(fixtures.topics.findByFamilyId(1L, "active")).thenReturn(List.of(topic(10L, 2L, "玩具收纳")));
        when(fixtures.playbooks.findActiveByFamilyId(1L)).thenReturn(List.of(
                playbook(20L, 10L, "收玩具时先连接", List.of("提前提醒"))));
        when(fixtures.rules.findRecentByFamily(1L, 40)).thenReturn(List.of());
        when(fixtures.regulations.findRecentByFamilyAndChild(1L, 2L, 20)).thenReturn(List.of());
        when(fixtures.memories.findByFamilyIdOrderByOccurredDateDesc(1L)).thenReturn(List.of());
        when(fixtures.tasks.findCompleted(1L)).thenReturn(List.of());
        ChildDecisionDraft draft = fixtures.service.draft(1L, new ChildDecisionDraftRequest(2L, "收玩具"));
        String key = draft.taskDraft().decisionContext().confirmationKey();
        ChildDecisionSession claimed = new ChildDecisionSession(
                61L, 1L, 2L, "收玩具", "continue", List.of(), null, null, null, key, null,
                Instant.EPOCH, Instant.EPOCH);
        when(fixtures.sessions.findByConfirmationKey(1L, key))
                .thenReturn(Optional.empty(), Optional.of(claimed));
        ArgumentCaptor<ChildDecisionSession> captor = ArgumentCaptor.forClass(ChildDecisionSession.class);

        ChildDecisionService.DecisionClaim result = fixtures.service.claimConfirmation(
                1L,
                new TaskDecisionContext(key, 999L, "客户端篡改", "adjust", 999L, "other", "篡改"));

        assertThat(result.sessionId()).isEqualTo(61L);
        verify(fixtures.sessions).claim(captor.capture());
        assertThat(captor.getValue().childMemberId()).isEqualTo(2L);
        assertThat(captor.getValue().query()).isEqualTo("收玩具");
        assertThat(captor.getValue().decisionMode()).isEqualTo("continue");
        assertThat(captor.getValue().sourceSnapshot()).extracting(ChildDecisionSource::sourceId).containsExactly(20L);
    }

    @Test
    void adjustDraftRejectsMissingReasonAndForeignChildSession() {
        Fixtures fixtures = fixtures();
        when(fixtures.sessions.findByIdAndFamilyId(70L, 1L)).thenReturn(Optional.of(
                new ChildDecisionSession(70L, 1L, 2L, "收玩具", "continue", List.of(), null, null, null,
                        "b74f69a9-6d9d-41fc-a23f-1c0b6f66996b", 100L, Instant.EPOCH, Instant.EPOCH)));
        when(fixtures.sessions.findByIdAndFamilyId(71L, 1L)).thenReturn(Optional.of(
                new ChildDecisionSession(71L, 1L, 3L, "收玩具", "continue", List.of(), null, null, null,
                        "7fca9ef8-e239-4fe4-aa7f-257a170af9fd", 101L, Instant.EPOCH, Instant.EPOCH)));

        assertThatThrownBy(() -> fixtures.service.draft(
                1L, new ChildDecisionDraftRequest(2L, "收玩具", "adjust", 70L, null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("请选择调整原因");
        assertThatThrownBy(() -> fixtures.service.draft(
                1L, new ChildDecisionDraftRequest(2L, "收玩具", "adjust", 71L, "other", null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("上次决策不属于当前孩子");
    }

    private static Fixtures fixtures() {
        FamilyRepository families = mock(FamilyRepository.class);
        when(families.findById(1L)).thenReturn(Optional.of(new Family(1L, "我的家庭", "Asia/Shanghai", Instant.EPOCH, Instant.EPOCH)));
        MemberRepository members = mock(MemberRepository.class);
        when(members.findByFamilyId(1L)).thenReturn(List.of(new Member(2L, 1L, "孩子", "child", null, null, Instant.EPOCH, Instant.EPOCH)));
        ChildTopicRepository topics = mock(ChildTopicRepository.class);
        ChildPlaybookRepository playbooks = mock(ChildPlaybookRepository.class);
        ChildReviewRepository rules = mock(ChildReviewRepository.class);
        ChildRegulationReviewRepository regulations = mock(ChildRegulationReviewRepository.class);
        MemoryRepository memories = mock(MemoryRepository.class);
        TaskRepository tasks = mock(TaskRepository.class);
        ChildDecisionSessionRepository sessions = mock(ChildDecisionSessionRepository.class);
        when(sessions.findRecentConfirmed(1L, 2L, 30)).thenReturn(List.of());
        ChildDecisionService service = new ChildDecisionService(
                topics, playbooks, rules, regulations, families, members, memories, tasks, sessions,
                AiStructuredCall.forTesting(() -> true, new PromptLoader("v2"), true, true, prompt -> "{}"),
                Clock.fixed(Instant.parse("2026-07-23T12:00:00Z"), ZoneOffset.UTC));
        return new Fixtures(service, topics, playbooks, rules, regulations, memories, tasks, sessions);
    }

    private static ChildGrowthTopic topic(Long id, Long childId, String title) {
        return new ChildGrowthTopic(id, 1L, childId, title, "rule_building", "规则建立", "active", Instant.EPOCH, Instant.EPOCH);
    }

    private static ChildRulePlaybook playbook(Long id, Long topicId, String title, List<String> steps) {
        return new ChildRulePlaybook(id, 1L, topicId, null, title, "减少冲突", "收玩具转换", steps,
                List.of("我陪你一起"), List.of("不要突然催促"), List.of("只收前三件"), "恢复更快", "已有记录", "active", 1, null,
                Instant.EPOCH, Instant.parse("2026-07-22T00:00:00Z"));
    }

    private static ChildDecisionSession session(Long id, Long taskId, String query) {
        return new ChildDecisionSession(
                id, 1L, 2L, query, "continue",
                List.of(new ChildDecisionSource("rule_playbook", 20L, "收玩具方法", "提前提醒", LocalDate.of(2026, 7, 20), "private", "关键词相关")),
                null, null, null, UUID.randomUUID().toString(), taskId, Instant.EPOCH, Instant.EPOCH);
    }

    private static FamilyTask replayTask(Long id, String status, TaskOutcomeFeedback feedback) {
        return new FamilyTask(
                id, 1L, "收玩具时提前提醒", "先连接再行动", 1L, LocalDate.of(2026, 7, 24), LocalTime.of(20, 0),
                status, "ai_inbox", null, "private", feedback == null && "done".equals(status) ? 4 : null, null, feedback,
                Instant.EPOCH, Instant.parse("2026-07-23T12:00:00Z"));
    }

    private record Fixtures(
            ChildDecisionService service,
            ChildTopicRepository topics,
            ChildPlaybookRepository playbooks,
            ChildReviewRepository rules,
            ChildRegulationReviewRepository regulations,
            MemoryRepository memories,
            TaskRepository tasks,
            ChildDecisionSessionRepository sessions) {}
}
