package com.familyos.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.journal.AiSuggestion;
import com.familyos.journal.DailyJournal;
import com.familyos.journal.JournalService;
import com.familyos.journal.SuggestionRepository;
import com.familyos.memory.FamilyMemory;
import com.familyos.memory.MemoryRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class TaskDraftServiceUnitTest {

    @Test
    void fromSuggestionBuildsEditableDraftWithoutPersistingTask() {
        TaskRepository tasks = mock(TaskRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        TaskDraftService service = service(
                familyRepository(),
                mock(MemberRepository.class),
                mock(JournalService.class),
                mock(MemoryRepository.class),
                suggestions,
                tasks,
                mock(PromptLoader.class),
                () -> true,
                false,
                false,
                ignored -> {
                    throw new AssertionError("model should not be called");
                });

        when(suggestions.findById(30L)).thenReturn(Optional.of(suggestion(30L)));
        when(tasks.findByFamilyIdAndSource(1L, "ai_suggestion", 30L)).thenReturn(Optional.empty());

        TaskDraft draft = service.fromSuggestion(1L, 30L);

        assertThat(draft.title()).isEqualTo("明天睡前提前收玩具");
        assertThat(draft.description())
                .contains("理由：减少睡前拉扯")
                .contains("1. 提前十分钟提醒")
                .contains("建议话术：我们先把积木送回家");
        assertThat(draft.dueDate()).isEqualTo(LocalDate.parse("2026-07-03"));
        assertThat(draft.sourceType()).isEqualTo("ai_suggestion");
        assertThat(draft.sourceId()).isEqualTo(30L);
        assertThat(draft.confidence()).isEqualTo(1.0);
        verify(tasks, never()).insert(any());
        verify(tasks, never()).update(any());
    }

    @Test
    void fromSuggestionRejectsDuplicateConversion() {
        TaskRepository tasks = mock(TaskRepository.class);
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        TaskDraftService service = service(
                familyRepository(),
                mock(MemberRepository.class),
                mock(JournalService.class),
                mock(MemoryRepository.class),
                suggestions,
                tasks,
                mock(PromptLoader.class),
                () -> true,
                false,
                false,
                ignored -> "");

        when(suggestions.findById(30L)).thenReturn(Optional.of(suggestion(30L)));
        when(tasks.findByFamilyIdAndSource(1L, "ai_suggestion", 30L))
                .thenReturn(Optional.of(task()));

        assertThatThrownBy(() -> service.fromSuggestion(1L, 30L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("这条建议已转为任务");
    }

    @Test
    void fakeInboxDraftUsesInputTodayAndLowConfidence() {
        MemberRepository members = mock(MemberRepository.class);
        JournalService journals = mock(JournalService.class);
        MemoryRepository memories = mock(MemoryRepository.class);
        TaskDraftService service = service(
                familyRepository(),
                members,
                journals,
                memories,
                mock(SuggestionRepository.class),
                mock(TaskRepository.class),
                mock(PromptLoader.class),
                () -> true,
                true,
                true,
                ignored -> {
                    throw new AssertionError("model should not be called in fake mode");
                });

        TaskDraft draft = service.fromInbox(1L, new TaskDraftRequest("  晚上 8 点开始睡前流程  "));

        assertThat(draft.title()).isEqualTo("晚上 8 点开始睡前流程");
        assertThat(draft.description()).isNull();
        assertThat(draft.dueDate()).isEqualTo(LocalDate.parse("2026-07-03"));
        assertThat(draft.dueTime()).isNull();
        assertThat(draft.sourceType()).isEqualTo("ai_inbox");
        assertThat(draft.confidence()).isEqualTo(0.6);
        verifyNoInteractions(members, journals, memories);
    }

    @Test
    void inboxRejectsBlankInput() {
        TaskDraftService service = service(
                familyRepository(),
                mock(MemberRepository.class),
                mock(JournalService.class),
                mock(MemoryRepository.class),
                mock(SuggestionRepository.class),
                mock(TaskRepository.class),
                mock(PromptLoader.class),
                () -> true,
                true,
                true,
                ignored -> "");

        assertThatThrownBy(() -> service.fromInbox(1L, new TaskDraftRequest(" ")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("请输入要交代的家庭事务");
    }

    @Test
    void inboxRejectsUnconfiguredProviderWhenFakeIsDisabled() {
        TaskDraftService service = service(
                familyRepository(),
                mock(MemberRepository.class),
                mock(JournalService.class),
                mock(MemoryRepository.class),
                mock(SuggestionRepository.class),
                mock(TaskRepository.class),
                mock(PromptLoader.class),
                () -> true,
                false,
                false,
                ignored -> "");

        assertThatThrownBy(() -> service.fromInbox(1L, new TaskDraftRequest("提醒我明天联系奶奶")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
    }

    @Test
    void inboxCallsModelAndNormalizesOutput() {
        MemberRepository members = mock(MemberRepository.class);
        JournalService journals = mock(JournalService.class);
        MemoryRepository memories = mock(MemoryRepository.class);
        PromptLoader promptLoader = mock(PromptLoader.class);
        AtomicReference<String> promptRef = new AtomicReference<>();
        TaskDraftService service = service(
                familyRepository(),
                members,
                journals,
                memories,
                mock(SuggestionRepository.class),
                mock(TaskRepository.class),
                promptLoader,
                () -> true,
                false,
                true,
                prompt -> {
                    promptRef.set(prompt);
                    return """
                            {
                              "title": "  给奶奶打电话  ",
                              "description": "  问问今天身体和晚饭  ",
                              "due_date": "2026-07-04",
                              "due_time": "19:30:00",
                              "assigned_member_id": 2,
                              "sensitivity_level": "private",
                              "confidence": 1.4,
                              "clarification_question": "  时间可再确认  "
                            }
                            """;
                });

        when(members.findByFamilyId(1L)).thenReturn(List.of(member(2L)));
        when(journals.recent(1L, LocalDate.parse("2026-06-26"), LocalDate.parse("2026-07-04")))
                .thenReturn(List.of(journal()));
        when(memories.findByFamilyIdOrderByOccurredDateDesc(1L)).thenReturn(List.of(memory()));
        when(promptLoader.taskDraft()).thenReturn("{context}\n{outputSchema}");

        TaskDraft draft = service.fromInbox(1L, new TaskDraftRequest("明天晚上给奶奶打电话"));

        assertThat(draft.title()).isEqualTo("给奶奶打电话");
        assertThat(draft.description()).isEqualTo("问问今天身体和晚饭");
        assertThat(draft.dueDate()).isEqualTo(LocalDate.parse("2026-07-04"));
        assertThat(draft.dueTime()).isEqualTo(LocalTime.parse("19:30:00"));
        assertThat(draft.assignedMemberId()).isEqualTo(2L);
        assertThat(draft.sensitivityLevel()).isEqualTo("private");
        assertThat(draft.confidence()).isEqualTo(1.0);
        assertThat(draft.clarificationQuestion()).isEqualTo("时间可再确认");
        assertThat(promptRef.get())
                .contains("明天晚上给奶奶打电话")
                .contains("今天孩子主动说谢谢")
                .contains("奶奶喜欢晚饭后聊天");
    }

    @Test
    void inboxRejectsModelOutputWithoutTitleAsParseFailure() {
        TaskDraftService service = service(
                familyRepository(),
                members(2L),
                journals(),
                memories(),
                mock(SuggestionRepository.class),
                mock(TaskRepository.class),
                promptLoader(),
                () -> true,
                false,
                true,
                ignored -> "{\"title\":\" \",\"confidence\":0.8}");

        assertThatThrownBy(() -> service.fromInbox(1L, new TaskDraftRequest("安排一件事")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).code())
                .isEqualTo(ErrorCode.AI_PARSE_FAILED);
    }

    private static TaskDraftService service(
            FamilyRepository families,
            MemberRepository members,
            JournalService journals,
            MemoryRepository memories,
            SuggestionRepository suggestions,
            TaskRepository tasks,
            PromptLoader promptLoader,
            java.util.function.BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            java.util.function.Function<String, String> modelCaller) {
        return new TaskDraftService(
                families,
                members,
                journals,
                memories,
                suggestions,
                tasks,
                promptLoader,
                cloudAllowed,
                fakeResponseEnabled,
                providerConfigured,
                modelCaller,
                Clock.fixed(Instant.parse("2026-07-02T16:30:00Z"), ZoneOffset.UTC));
    }

    private static FamilyRepository familyRepository() {
        FamilyRepository families = mock(FamilyRepository.class);
        when(families.findById(1L)).thenReturn(Optional.of(new Family(
                1L,
                "我的家庭",
                "Asia/Shanghai",
                Instant.parse("2026-07-01T00:00:00Z"),
                Instant.parse("2026-07-01T00:00:00Z"))));
        return families;
    }

    private static MemberRepository members(Long id) {
        MemberRepository members = mock(MemberRepository.class);
        when(members.findByFamilyId(1L)).thenReturn(List.of(member(id)));
        return members;
    }

    private static JournalService journals() {
        JournalService journals = mock(JournalService.class);
        when(journals.recent(1L, LocalDate.parse("2026-06-26"), LocalDate.parse("2026-07-04")))
                .thenReturn(List.of());
        return journals;
    }

    private static MemoryRepository memories() {
        MemoryRepository memories = mock(MemoryRepository.class);
        when(memories.findByFamilyIdOrderByOccurredDateDesc(1L)).thenReturn(List.of());
        return memories;
    }

    private static PromptLoader promptLoader() {
        PromptLoader promptLoader = mock(PromptLoader.class);
        when(promptLoader.taskDraft()).thenReturn("{context}\n{outputSchema}");
        return promptLoader;
    }

    private static AiSuggestion suggestion(Long id) {
        Instant now = Instant.parse("2026-07-01T00:00:00Z");
        return new AiSuggestion(
                id,
                1L,
                20L,
                LocalDate.parse("2026-07-03"),
                "明天睡前提前收玩具",
                "减少睡前拉扯",
                List.of("提前十分钟提醒", "一起把玩具放回盒子"),
                "我们先把积木送回家",
                "pending",
                null,
                null,
                now,
                now);
    }

    private static FamilyTask task() {
        Instant now = Instant.parse("2026-07-01T00:00:00Z");
        return new FamilyTask(
                10L,
                1L,
                "已转任务",
                null,
                null,
                LocalDate.parse("2026-07-03"),
                null,
                "pending",
                "ai_suggestion",
                30L,
                "normal",
                null,
                null,
                now,
                now);
    }

    private static Member member(Long id) {
        return new Member(id, 1L, "爸爸", "father", null, null, Instant.EPOCH, Instant.EPOCH);
    }

    private static DailyJournal journal() {
        Instant now = Instant.parse("2026-07-02T00:00:00Z");
        return new DailyJournal(
                100L,
                1L,
                null,
                LocalDate.parse("2026-07-02"),
                "今天孩子主动说谢谢",
                List.of(),
                List.of("育儿"),
                "happy",
                false,
                null,
                null,
                "normal",
                true,
                true,
                now,
                now);
    }

    private static FamilyMemory memory() {
        Instant now = Instant.parse("2026-07-01T00:00:00Z");
        return new FamilyMemory(
                200L,
                1L,
                null,
                "奶奶喜欢晚饭后聊天",
                "奶奶通常在晚饭后更愿意接电话。",
                List.of("老人"),
                LocalDate.parse("2026-07-01"),
                "normal",
                now,
                now);
    }
}
