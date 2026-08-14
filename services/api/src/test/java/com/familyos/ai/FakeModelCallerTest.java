package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.familyos.journal.DailyJournal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.converter.BeanOutputConverter;

class FakeModelCallerTest {

    @Test
    void fakeModelUsesMemoryEligibleJournalId() {
        DailyJournal memoryDisallowed = journal(101L, false);
        DailyJournal memoryAllowed = journal(202L, true);

        String json = FamilyCoachService.fakeSummaryJson(List.of(memoryDisallowed, memoryAllowed));
        DailySummaryOutput output = new BeanOutputConverter<>(DailySummaryOutput.class).convert(json);

        assertThat(output).isNotNull();
        assertThat(output.memoryCandidates()).hasSize(1);
        assertThat(output.memoryCandidates().getFirst().sourceJournalIds()).containsExactly(202L);
    }

    @Test
    void fakeModelFallsBackToJournalIdOneWhenNothingIsMemoryEligible() {
        DailyJournal memoryDisallowed = journal(101L, false);

        String json = FamilyCoachService.fakeSummaryJson(List.of(memoryDisallowed));
        DailySummaryOutput output = new BeanOutputConverter<>(DailySummaryOutput.class).convert(json);

        assertThat(output).isNotNull();
        assertThat(output.memoryCandidates()).hasSize(1);
        assertThat(output.memoryCandidates().getFirst().sourceJournalIds()).containsExactly(1L);
    }

    private static DailyJournal journal(Long id, boolean memoryCandidateAllowed) {
        Instant createdAt = Instant.parse("2026-06-19T01:00:00Z");
        return new DailyJournal(
                id,
                1L,
                null,
                LocalDate.parse("2099-06-19"),
                "今天孩子主动说谢谢",
                List.of(),
                List.of("育儿", "记忆"),
                "happy",
                false,
                "晚饭时主动说谢谢",
                null,
                "normal",
                true,
                memoryCandidateAllowed,
                createdAt,
                createdAt);
    }
}
