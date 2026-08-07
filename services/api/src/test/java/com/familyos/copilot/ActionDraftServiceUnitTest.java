package com.familyos.copilot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.familyos.ai.PromptLoader;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.family.Member;
import com.familyos.family.MemberRepository;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ActionDraftServiceUnitTest {

    @Test
    void fakeModeCreatesEditableMedicalListWithoutReadingExtraContext() {
        MemberRepository members = mock(MemberRepository.class);
        ActionDraftService service = service(
                familyRepository(),
                members,
                mock(PromptLoader.class),
                () -> true,
                true,
                true,
                ignored -> {
                    throw new AssertionError("fake mode must not call the model");
                });

        ActionDraft draft = service.create(
                1L,
                new ActionDraftRequest("奶奶明天体检，把证件和检查材料列成清单", null));

        assertThat(draft.intent()).isEqualTo("list");
        assertThat(draft.draftKey()).isNotBlank();
        assertThat(draft.taskDraft()).isNull();
        assertThat(draft.listDraft().listType()).isEqualTo("medical");
        assertThat(draft.listDraft().targetDate()).isEqualTo(LocalDate.parse("2026-07-04"));
        assertThat(draft.listDraft().sensitivityLevel()).isEqualTo("private");
        assertThat(draft.listDraft().items()).extracting(ListDraftItem::content)
                .contains("身份证件", "医保卡", "已有检查材料");
        verifyNoInteractions(members);
    }

    @Test
    void fakeModeReturnsQuestionForUnsupportedCalendarInputAndCanBeCorrected() {
        ActionDraftService service = service(
                familyRepository(),
                mock(MemberRepository.class),
                mock(PromptLoader.class),
                () -> true,
                true,
                true,
                ignored -> "");

        ActionDraft question = service.create(1L, new ActionDraftRequest("周五安排到家庭日历", null));
        ActionDraft corrected = service.create(1L, new ActionDraftRequest("周五安排到家庭日历", "task"));

        assertThat(question.intent()).isEqualTo("question");
        assertThat(question.draftKey()).isNull();
        assertThat(question.question()).contains("任务").contains("清单");
        assertThat(corrected.intent()).isEqualTo("task");
        assertThat(corrected.taskDraft().sourceType()).isEqualTo("ai_inbox");
    }

    @Test
    void realModeUsesOnlyMinimalFamilyContextAndNormalizesList() {
        MemberRepository members = mock(MemberRepository.class);
        PromptLoader promptLoader = mock(PromptLoader.class);
        AtomicReference<String> prompt = new AtomicReference<>();
        ActionDraftService service = service(
                familyRepository(),
                members,
                promptLoader,
                () -> true,
                false,
                true,
                value -> {
                    prompt.set(value);
                    return """
                            {
                              "intent": "list",
                              "confidence": 0.91,
                              "summary": "已整理体检准备。",
                              "task_draft": null,
                              "list_draft": {
                                "title": "  奶奶体检准备  ",
                                "list_type": "medical",
                                "target_date": "2026-07-04",
                                "sensitivity_level": "private",
                                "items": [
                                  {"content": " 医保卡 ", "quantity": null, "note": null},
                                  {"content": " 检查单 ", "quantity": "1 份", "note": null}
                                ]
                              },
                              "question": null
                            }
                            """;
                });
        when(promptLoader.actionDraft()).thenReturn("{context}\n{outputSchema}");
        when(members.findByFamilyId(1L)).thenReturn(List.of(member()));

        ActionDraft result = service.create(1L, new ActionDraftRequest("明天奶奶体检要带什么", "list"));

        assertThat(result.intent()).isEqualTo("list");
        assertThat(result.listDraft().title()).isEqualTo("奶奶体检准备");
        assertThat(result.listDraft().items()).extracting(ListDraftItem::content)
                .containsExactly("医保卡", "检查单");
        assertThat(prompt.get())
                .contains("timezone: Asia/Shanghai")
                .contains("preferredType: list")
                .contains("name 奶奶 role grandmother")
                .contains("明天奶奶体检要带什么")
                .doesNotContain("recentJournals", "memories", "journal");
    }

    @Test
    void rejectsMultipleBusinessPayloads() {
        PromptLoader promptLoader = mock(PromptLoader.class);
        ActionDraftService service = service(
                familyRepository(),
                memberRepository(),
                promptLoader,
                () -> true,
                false,
                true,
                ignored -> """
                        {
                          "intent":"task",
                          "confidence":0.9,
                          "summary":"重复对象",
                          "task_draft":{"title":"联系奶奶"},
                          "list_draft":{"title":"准备","items":[{"content":"水杯"}]},
                          "question":null
                        }
                        """);
        when(promptLoader.actionDraft()).thenReturn("{context}\n{outputSchema}");

        assertThatThrownBy(() -> service.create(1L, new ActionDraftRequest("安排家庭事务", null)))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).code())
                .isEqualTo(ErrorCode.AI_PARSE_FAILED);
    }

    @Test
    void cloudDisabledStopsBeforeProviderOrModel() {
        ActionDraftService service = service(
                familyRepository(),
                mock(MemberRepository.class),
                mock(PromptLoader.class),
                () -> false,
                false,
                false,
                ignored -> {
                    throw new AssertionError("model must not be called");
                });

        assertThatThrownBy(() -> service.create(1L, new ActionDraftRequest("列一张清单", null)))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).code())
                .isEqualTo(ErrorCode.CLOUD_MODEL_DISABLED);
    }

    private static ActionDraftService service(
            FamilyRepository families,
            MemberRepository members,
            PromptLoader promptLoader,
            java.util.function.BooleanSupplier cloudAllowed,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            java.util.function.Function<String, String> modelCaller) {
        return new ActionDraftService(
                families,
                members,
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
                Instant.EPOCH,
                Instant.EPOCH)));
        return families;
    }

    private static MemberRepository memberRepository() {
        MemberRepository members = mock(MemberRepository.class);
        when(members.findByFamilyId(1L)).thenReturn(List.of(member()));
        return members;
    }

    private static Member member() {
        return new Member(2L, 1L, "奶奶", "grandmother", null, null, Instant.EPOCH, Instant.EPOCH);
    }
}
