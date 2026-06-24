package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.Test;
import org.springframework.ai.converter.BeanOutputConverter;

class DailySummaryOutputParseTest {

    @Test
    void parsesValidJson() {
        BeanOutputConverter<DailySummaryOutput> converter = new BeanOutputConverter<>(DailySummaryOutput.class);
        String json = """
                {
                  "summary": "今天整体平稳",
                  "positiveSignals": ["孩子主动收拾玩具"],
                  "attentionPoints": ["睡前有点哭闹"],
                  "tomorrowAction": {
                    "title": "睡前先帮孩子说出情绪",
                    "reason": "孩子哭闹时讲道理无效",
                    "steps": ["蹲下来", "复述他的感受"],
                    "suggestedWords": "我知道你不想睡，对吗？"
                  },
                  "memoryCandidates": [
                    {"title":"孩子第一次说谢谢","content":"晚饭时主动说谢谢。","reason":"语言发展","sensitivity":"normal","sourceJournalIds":[1]}
                  ],
                  "riskFlags": []
                }
                """;

        DailySummaryOutput output = converter.convert(json);

        assertThat(output).isNotNull();
        assertThat(output.tomorrowAction().title()).isEqualTo("睡前先帮孩子说出情绪");
        assertThat(output.memoryCandidates()).hasSize(1);
        assertThat(output.memoryCandidates().getFirst().sourceJournalIds()).containsExactly(1L);
    }

    @Test
    void parseThrowsOnInvalidJson() {
        BeanOutputConverter<DailySummaryOutput> converter = new BeanOutputConverter<>(DailySummaryOutput.class);
        assertThatExceptionOfType(RuntimeException.class)
                .isThrownBy(() -> converter.convert("not json"));
    }
}
