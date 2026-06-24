package com.familyos.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.family.Family;
import com.familyos.family.FamilyRepository;
import com.familyos.shared.web.BusinessException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class SuggestionControllerTest {

    @Test
    void defaultForDateUsesFamilyTimezone() {
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        FamilyRepository families = mock(FamilyRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC);
        SuggestionController controller = new SuggestionController(suggestions, families, clock);

        when(families.single()).thenReturn(family("Asia/Shanghai"));
        when(suggestions.findFirstByFamilyIdAndForDateOrderByCreatedAtDesc(1L, LocalDate.parse("2026-06-19")))
                .thenReturn(Optional.empty());

        AiSuggestion result = controller.forDate(null, null);

        assertThat(result).isNull();
        verify(suggestions).findFirstByFamilyIdAndForDateOrderByCreatedAtDesc(1L, LocalDate.parse("2026-06-19"));
    }

    @Test
    void snakeCaseForDateRequestParamSelectsExplicitDate() throws Exception {
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        FamilyRepository families = mock(FamilyRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC);
        SuggestionController controller = new SuggestionController(suggestions, families, clock);

        when(families.single()).thenReturn(family("Asia/Shanghai"));
        when(suggestions.findFirstByFamilyIdAndForDateOrderByCreatedAtDesc(1L, LocalDate.parse("2026-06-20")))
                .thenReturn(Optional.empty());

        MockMvcBuilders.standaloneSetup(controller)
                .build()
                .perform(get("/api/v1/suggestions").param("for_date", "2026-06-20"))
                .andExpect(status().isOk());

        verify(suggestions).findFirstByFamilyIdAndForDateOrderByCreatedAtDesc(1L, LocalDate.parse("2026-06-20"));
    }

    @Test
    void invalidFamilyTimezoneReturnsValidationError() {
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        FamilyRepository families = mock(FamilyRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC);
        SuggestionController controller = new SuggestionController(suggestions, families, clock);

        when(families.single()).thenReturn(family("Mars/Base"));

        assertThatThrownBy(() -> controller.forDate(null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("家庭时区无效");
    }

    @Test
    void feedbackUsesInjectedClockForUpdatedAt() {
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        FamilyRepository families = mock(FamilyRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC);
        SuggestionController controller = new SuggestionController(suggestions, families, clock);
        AiSuggestion existing = suggestion();

        when(suggestions.findById(10L)).thenReturn(Optional.of(existing));
        when(suggestions.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));

        AiSuggestion updated = controller.feedback(10L, new FeedbackRequest(" done ", 4, "  有用  "));

        assertThat(updated.status()).isEqualTo("done");
        assertThat(updated.feedbackScore()).isEqualTo(4);
        assertThat(updated.feedbackNote()).isEqualTo("有用");
        assertThat(updated.updatedAt()).isEqualTo(Instant.parse("2026-06-18T16:30:00Z"));
    }

    @Test
    void feedbackAcceptsSnakeCaseJsonFields() throws Exception {
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        SuggestionController controller = new SuggestionController(
                suggestions,
                mock(FamilyRepository.class),
                Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC));
        FeedbackRequest req = new ObjectMapper().readValue(
                "{\"status\":\"done\",\"feedback_score\":5,\"feedback_note\":\" 已执行 \"}",
                FeedbackRequest.class);

        when(suggestions.findById(10L)).thenReturn(Optional.of(suggestion()));
        when(suggestions.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));

        AiSuggestion updated = controller.feedback(10L, req);

        assertThat(updated.status()).isEqualTo("done");
        assertThat(updated.feedbackScore()).isEqualTo(5);
        assertThat(updated.feedbackNote()).isEqualTo("已执行");
    }

    @Test
    void feedbackRejectsInvalidStatusAndScore() {
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        SuggestionController controller = new SuggestionController(
                suggestions,
                mock(FamilyRepository.class),
                Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC));
        when(suggestions.findById(10L)).thenReturn(Optional.of(suggestion()));

        assertThatThrownBy(() -> controller.feedback(10L, new FeedbackRequest("maybe", 4, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("建议状态无效");
        assertThatThrownBy(() -> controller.feedback(10L, new FeedbackRequest("done", 6, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("有用度必须在 1-5 之间");
    }

    @Test
    void feedbackRequiresScoreWhenMarkingDoneOrSkipped() {
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        SuggestionController controller = new SuggestionController(
                suggestions,
                mock(FamilyRepository.class),
                Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC));
        when(suggestions.findById(10L)).thenReturn(Optional.of(suggestion()));

        assertThatThrownBy(() -> controller.feedback(10L, new FeedbackRequest("done", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("标记执行状态时必须选择有用度");
        assertThatThrownBy(() -> controller.feedback(10L, new FeedbackRequest("skipped", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("标记执行状态时必须选择有用度");
        verify(suggestions, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void feedbackRejectsPendingWithScoreOrNote() {
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        SuggestionController controller = new SuggestionController(
                suggestions,
                mock(FamilyRepository.class),
                Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC));
        when(suggestions.findById(10L)).thenReturn(Optional.of(suggestion()));

        assertThatThrownBy(() -> controller.feedback(10L, new FeedbackRequest("pending", 3, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("待执行状态不能填写反馈");
        assertThatThrownBy(() -> controller.feedback(10L, new FeedbackRequest("pending", null, "先记一笔")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("待执行状态不能填写反馈");
        verify(suggestions, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void feedbackRejectsEmptyBody() {
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        SuggestionController controller = new SuggestionController(
                suggestions,
                mock(FamilyRepository.class),
                Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC));

        assertThatThrownBy(() -> controller.feedback(10L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("反馈内容不能为空");
        verify(suggestions, never()).findById(10L);
    }

    @Test
    void feedbackNormalizesBlankNoteToNullAndRejectsLongNote() {
        SuggestionRepository suggestions = mock(SuggestionRepository.class);
        SuggestionController controller = new SuggestionController(
                suggestions,
                mock(FamilyRepository.class),
                Clock.fixed(Instant.parse("2026-06-18T16:30:00Z"), ZoneOffset.UTC));
        when(suggestions.findById(10L)).thenReturn(Optional.of(suggestion()));
        when(suggestions.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));

        AiSuggestion updated = controller.feedback(10L, new FeedbackRequest(null, null, "   "));

        assertThat(updated.feedbackNote()).isNull();
        assertThatThrownBy(() -> controller.feedback(10L, new FeedbackRequest(null, null, "x".repeat(501))))
                .isInstanceOf(BusinessException.class)
                .hasMessage("反馈备注最多 500 字");
    }

    private static Family family(String timezone) {
        Instant now = Instant.parse("2026-06-18T16:30:00Z");
        return new Family(1L, "我的家庭", timezone, now, now);
    }

    private static AiSuggestion suggestion() {
        return new AiSuggestion(
                10L,
                1L,
                20L,
                LocalDate.parse("2026-06-19"),
                "明日行动",
                "理由",
                List.of("第一步"),
                "可以这样说",
                "pending",
                null,
                null,
                Instant.parse("2026-06-18T01:00:00Z"),
                Instant.parse("2026-06-18T01:00:00Z"));
    }
}
