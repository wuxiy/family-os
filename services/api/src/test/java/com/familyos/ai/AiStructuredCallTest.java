package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class AiStructuredCallTest {

    record SampleOutput(String title, Integer score) {}

    private static final PromptLoader PROMPTS = new PromptLoader("v2");

    private static AiCallRequest<SampleOutput> request(java.util.function.Supplier<String> fakeJson) {
        return new AiCallRequest<>("test-op", "task-draft", () -> "CTX-MARKER", SampleOutput.class,
                fakeJson == null ? () -> "{}" : fakeJson);
    }

    private static AiStructuredCall pipeline(Function<String, String> modelCaller) {
        return AiStructuredCall.forTesting(() -> true, PROMPTS, false, true, modelCaller);
    }

    @Test
    void cloudDisabledShortCircuitsBeforeAnythingElse() {
        AiStructuredCall ai = AiStructuredCall.forTesting(() -> false, PROMPTS, false, true, prompt -> "{}");
        assertThatThrownBy(() -> ai.call(request(null)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.CLOUD_MODEL_DISABLED);
    }

    @Test
    void unconfiguredProviderIsRejected() {
        AiStructuredCall ai = AiStructuredCall.forTesting(() -> true, PROMPTS, false, false, prompt -> "{}");
        assertThatThrownBy(() -> ai.call(request(null)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.AI_PROVIDER_NOT_CONFIGURED);
    }

    @Test
    void gatewayFailureIsClassifiedAsCallFailedNotParseFailed() {
        // Regression: a drifted copy in ChildRegulationService used to report
        // gateway timeouts as AI_PARSE_FAILED.
        AiStructuredCall ai = pipeline(prompt -> {
            throw new IllegalStateException("provider down");
        });
        assertThatThrownBy(() -> ai.call(request(null)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.AI_CALL_FAILED);
    }

    @Test
    void parsesFencedJson() {
        AiStructuredCall ai = pipeline(prompt -> "```json\n{\"title\":\"倒垃圾\",\"score\":3}\n```");
        SampleOutput output = ai.call(request(null));
        assertThat(output.title()).isEqualTo("倒垃圾");
        assertThat(output.score()).isEqualTo(3);
    }

    @Test
    void parsesJsonEmbeddedInProse() {
        AiStructuredCall ai = pipeline(prompt -> "好的，结果如下：{\"title\":\"买菜\"} 以上。");
        assertThat(ai.call(request(null)).title()).isEqualTo("买菜");
    }

    @Test
    void nullOrBlankResponseIsParseFailure() {
        assertThatThrownBy(() -> pipeline(prompt -> null).call(request(null)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.AI_PARSE_FAILED);
    }

    @Test
    void malformedJsonIsParseFailure() {
        assertThatThrownBy(() -> pipeline(prompt -> "{not json").call(request(null)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.AI_PARSE_FAILED);
    }

    @Test
    void fakeModeParsesCannedJsonThroughTheRealPath() {
        AiStructuredCall ai = AiStructuredCall.forTesting(() -> true, PROMPTS, true, false,
                prompt -> {
                    throw new AssertionError("fake mode must not call the model");
                });
        SampleOutput output = ai.call(new AiCallRequest<>("test-op", "task-draft", () -> "ctx",
                SampleOutput.class, () -> "{\"title\":\"罐头\",\"score\":1}"));
        assertThat(output.title()).isEqualTo("罐头");
    }

    @Test
    void fakeModeWithMalformedCannedJsonIsParseFailure() {
        AiStructuredCall ai = AiStructuredCall.forTesting(() -> true, PROMPTS, true, false, prompt -> "{}");
        assertThatThrownBy(() -> ai.call(new AiCallRequest<>("test-op", "task-draft", () -> "ctx",
                SampleOutput.class, () -> "{{{")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).code())
                .isEqualTo(ErrorCode.AI_PARSE_FAILED);
    }

    @Test
    void promptTemplateReceivesContextAndOutputSchema() {
        AtomicReference<String> seen = new AtomicReference<>();
        AiStructuredCall ai = pipeline(prompt -> {
            seen.set(prompt);
            return "{\"title\":\"x\"}";
        });
        ai.call(request(null));
        assertThat(seen.get()).contains("CTX-MARKER");
        assertThat(seen.get()).doesNotContain("{context}").doesNotContain("{outputSchema}");
    }
}
