package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.ai.converter.BeanOutputConverter;

class FakeModelCallerTest {

    @Test
    void fakeModelUsesMemoryEligibleJournalId() {
        String prompt = """
                # summaryEligibleJournals
                - journalId 101 日期 2099-06-19
                  内容：允许总结但不允许记忆

                # memoryEligibleJournals
                - journalId 202 日期 2099-06-19
                  内容：允许进入记忆候选

                # recentJournals
                - journalId 303 日期 2099-06-18
                  内容：最近记录
                """;

        String json = FamilyCoachService.fakeModelCaller().apply(prompt);
        DailySummaryOutput output = new BeanOutputConverter<>(DailySummaryOutput.class).convert(json);

        assertThat(output).isNotNull();
        assertThat(output.memoryCandidates()).hasSize(1);
        assertThat(output.memoryCandidates().getFirst().sourceJournalIds()).containsExactly(202L);
    }
}
