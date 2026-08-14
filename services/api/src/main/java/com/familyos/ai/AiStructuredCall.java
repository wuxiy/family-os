package com.familyos.ai;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The single structured-AI-call pipeline. Callers supply an {@link AiCallRequest}
 * and receive the parsed output object; everything between — the cloud/fake/
 * provider guards, prompt template assembly, the guarded gateway call, JSON
 * extraction, parsing, and call-vs-parse error classification — lives behind
 * this one interface.
 *
 * <p>Normalization (member mapping, sensitivity defaults, …) and persistence
 * stay in the calling service: those are domain knowledge, not pipeline.
 *
 * <p>Fake mode is an adapter at the model seam: the caller's canned JSON goes
 * through the same extract/parse path as a real provider response.
 *
 * <p>Error contract: gateway/transport failures surface as
 * {@link ErrorCode#AI_CALL_FAILED}; extraction/parse failures as
 * {@link ErrorCode#AI_PARSE_FAILED}. Classifying here keeps the two from being
 * confused by callers.
 */
@Component
public class AiStructuredCall {

    private final BooleanSupplier cloudAllowed;
    private final PromptLoader promptLoader;
    private final boolean fakeResponseEnabled;
    private final boolean providerConfigured;
    private final Function<String, String> modelCaller;
    private final AiModelGateway aiGateway;

    @Autowired
    public AiStructuredCall(
            CloudPermission cloudPermission,
            PromptLoader promptLoader,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${familyos.ai.provider-configured:}") String apiKey,
            ObjectProvider<ChatClient.Builder> chatClientBuilder,
            AiModelGateway aiGateway) {
        this(cloudPermission::isAllowed, promptLoader, fakeResponseEnabled,
                fakeResponseEnabled || (apiKey != null && !apiKey.isBlank()),
                defaultModelCaller(chatClientBuilder), aiGateway);
    }

    private AiStructuredCall(
            BooleanSupplier cloudAllowed,
            PromptLoader promptLoader,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller,
            AiModelGateway aiGateway) {
        this.cloudAllowed = cloudAllowed;
        this.promptLoader = promptLoader;
        this.fakeResponseEnabled = fakeResponseEnabled;
        this.providerConfigured = providerConfigured;
        this.modelCaller = modelCaller;
        this.aiGateway = aiGateway;
    }

    /**
     * Test adapter seam: builds a pipeline around a stub model caller and a
     * direct (unguarded) gateway, so tests exercise the real extract/parse
     * path without a provider or a transaction manager.
     */
    public static AiStructuredCall forTesting(
            BooleanSupplier cloudAllowed,
            PromptLoader promptLoader,
            boolean fakeResponseEnabled,
            boolean providerConfigured,
            Function<String, String> modelCaller) {
        return new AiStructuredCall(cloudAllowed, promptLoader, fakeResponseEnabled,
                providerConfigured, modelCaller, AiModelGateway.direct());
    }

    public <T> T call(AiCallRequest<T> request) {
        if (!cloudAllowed.getAsBoolean()) {
            throw new BusinessException(ErrorCode.CLOUD_MODEL_DISABLED, "云模型已关闭");
        }
        BeanOutputConverter<T> converter = new BeanOutputConverter<>(request.outputType());
        String raw;
        if (fakeResponseEnabled) {
            raw = request.fakeJson().get();
        } else {
            if (!providerConfigured) {
                throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED,
                        "AI Provider 未配置，请配置 DEEPSEEK_API_KEY 或开启 Fake AI");
            }
            String prompt = promptLoader.load(request.promptName())
                    .replace("{context}", request.context().get())
                    .replace("{outputSchema}", converter.getFormat());
            try {
                raw = aiGateway.call(request.operation(), prompt, modelCaller);
            } catch (Exception e) {
                throw new BusinessException(ErrorCode.AI_CALL_FAILED, "调用模型失败: " + e.getMessage());
            }
        }
        return parse(request, converter, raw);
    }

    private <T> T parse(AiCallRequest<T> request, BeanOutputConverter<T> converter, String raw) {
        try {
            T output = converter.convert(extractJson(raw));
            if (output == null) {
                throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型返回为空");
            }
            return output;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "解析模型返回失败: " + e.getMessage());
        }
    }

    private static String extractJson(String raw) {
        if (raw == null) {
            throw new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型没有返回内容");
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                trimmed = trimmed.substring(firstNewline + 1, lastFence).trim();
            }
        }
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return trimmed;
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        return trimmed;
    }

    private static Function<String, String> defaultModelCaller(ObjectProvider<ChatClient.Builder> builderProvider) {
        return prompt -> builderProvider.getObject().build().prompt().user(prompt).call().content();
    }
}
