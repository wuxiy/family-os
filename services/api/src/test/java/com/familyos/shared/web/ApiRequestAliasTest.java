package com.familyos.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.familyos.ai.AiSummaryController;
import com.familyos.family.MemberRequest;
import com.familyos.journal.FeedbackRequest;
import com.familyos.journal.JournalRequest;
import com.familyos.memory.MemoryController;
import com.familyos.memory.MemoryUpdateRequest;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ApiRequestAliasTest {
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void summaryRequestAcceptsSnakeCaseDate() throws Exception {
        AiSummaryController.SummaryRequest snakeCase = objectMapper.readValue("""
                {"journal_date":"2026-06-19"}
                """, AiSummaryController.SummaryRequest.class);
        AiSummaryController.SummaryRequest camelCase = objectMapper.readValue("""
                {"journalDate":"2026-06-20"}
                """, AiSummaryController.SummaryRequest.class);

        assertThat(snakeCase.journalDate()).isEqualTo(LocalDate.parse("2026-06-19"));
        assertThat(camelCase.journalDate()).isEqualTo(LocalDate.parse("2026-06-20"));
    }

    @Test
    void journalRequestAcceptsSnakeCaseFields() throws Exception {
        JournalRequest request = objectMapper.readValue("""
                {
                  "journal_date": "2026-06-19",
                  "author_member_id": 2,
                  "content": "内容",
                  "involved_member_ids": [3, 4],
                  "tags": ["育儿"],
                  "mood": "happy",
                  "has_conflict": true,
                  "memorable_moment": "值得保存",
                  "tomorrow_attention": "明天注意",
                  "sensitivity_level": "private",
                  "ai_allowed": false,
                  "memory_candidate_allowed": true
                }
                """, JournalRequest.class);

        assertThat(request.journalDate()).isEqualTo(LocalDate.parse("2026-06-19"));
        assertThat(request.authorMemberId()).isEqualTo(2L);
        assertThat(request.involvedMemberIds()).containsExactly(3L, 4L);
        assertThat(request.hasConflict()).isTrue();
        assertThat(request.memorableMoment()).isEqualTo("值得保存");
        assertThat(request.tomorrowAttention()).isEqualTo("明天注意");
        assertThat(request.sensitivityLevel()).isEqualTo("private");
        assertThat(request.aiAllowed()).isFalse();
        assertThat(request.memoryCandidateAllowed()).isTrue();
    }

    @Test
    void memberRequestAcceptsSnakeCaseBirthDate() throws Exception {
        MemberRequest request = objectMapper.readValue("""
                {"display_name":"孩子","role":"child","birth_date":"2020-05-20","notes":"备注"}
                """, MemberRequest.class);

        assertThat(request.displayName()).isEqualTo("孩子");
        assertThat(request.birthDate()).isEqualTo(LocalDate.parse("2020-05-20"));
    }

    @Test
    void feedbackRequestAcceptsSnakeCaseFields() throws Exception {
        FeedbackRequest request = objectMapper.readValue("""
                {"status":"done","feedback_score":4,"feedback_note":"可执行"}
                """, FeedbackRequest.class);

        assertThat(request.status()).isEqualTo("done");
        assertThat(request.feedbackScore()).isEqualTo(4);
        assertThat(request.feedbackNote()).isEqualTo("可执行");
    }

    @Test
    void memoryUpdateRequestAcceptsSnakeCaseFields() throws Exception {
        MemoryUpdateRequest request = objectMapper.readValue("""
                {
                  "title": "标题",
                  "content": "内容",
                  "tags": ["记忆"],
                  "occurred_date": "2026-06-19",
                  "sensitivity_level": "normal"
                }
                """, MemoryUpdateRequest.class);

        assertThat(request.occurredDate()).isEqualTo(LocalDate.parse("2026-06-19"));
        assertThat(request.sensitivityLevel()).isEqualTo("normal");
    }

    @Test
    void confirmCandidateRequestAcceptsSnakeCaseSensitiveFlag() throws Exception {
        MemoryController.ConfirmCandidateRequest request = objectMapper.readValue("""
                {"confirm_sensitive": true}
                """, MemoryController.ConfirmCandidateRequest.class);

        assertThat(request.confirmSensitive()).isTrue();
    }
}
