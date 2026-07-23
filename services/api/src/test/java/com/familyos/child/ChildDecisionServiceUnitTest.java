package com.familyos.child;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.memory.MemoryRepository;
import com.familyos.task.TaskRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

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
        ChildDecisionService service = new ChildDecisionService(
                topics, playbooks, rules, regulations, families, members, memories, tasks, mock(PromptLoader.class),
                true, true, true, prompt -> "{}", Clock.fixed(Instant.parse("2026-07-23T12:00:00Z"), ZoneOffset.UTC));
        return new Fixtures(service, topics, playbooks, rules, regulations, memories, tasks);
    }

    private static ChildGrowthTopic topic(Long id, Long childId, String title) {
        return new ChildGrowthTopic(id, 1L, childId, title, "rule_building", "规则建立", "active", Instant.EPOCH, Instant.EPOCH);
    }

    private static ChildRulePlaybook playbook(Long id, Long topicId, String title, List<String> steps) {
        return new ChildRulePlaybook(id, 1L, topicId, null, title, "减少冲突", "收玩具转换", steps,
                List.of("我陪你一起"), List.of("不要突然催促"), List.of("只收前三件"), "恢复更快", "已有记录", "active", 1, null,
                Instant.EPOCH, Instant.parse("2026-07-22T00:00:00Z"));
    }

    private record Fixtures(
            ChildDecisionService service,
            ChildTopicRepository topics,
            ChildPlaybookRepository playbooks,
            ChildReviewRepository rules,
            ChildRegulationReviewRepository regulations,
            MemoryRepository memories,
            TaskRepository tasks) {}
}
