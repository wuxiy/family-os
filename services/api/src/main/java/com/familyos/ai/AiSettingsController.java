package com.familyos.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai/settings")
public class AiSettingsController {
    private final String modelName;
    private final String baseUrl;
    private final String promptVersion;
    private final boolean cloudAllowed;
    private final boolean fakeResponseEnabled;
    private final String apiKey;

    public AiSettingsController(
            @Value("${spring.ai.deepseek.chat.options.model:deepseek-chat}") String modelName,
            @Value("${spring.ai.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${familyos.ai.prompt.daily-summary.version:v2}") String promptVersion,
            @Value("${familyos.ai.cloud-allowed:true}") boolean cloudAllowed,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${familyos.ai.provider-configured:}") String apiKey) {
        this.modelName = modelName;
        this.baseUrl = baseUrl;
        this.promptVersion = PromptLoader.normalizeVersion(promptVersion);
        this.cloudAllowed = cloudAllowed;
        this.fakeResponseEnabled = fakeResponseEnabled;
        this.apiKey = apiKey;
    }

    @GetMapping
    public AiSettings settings() {
        return new AiSettings(
                "deepseek",
                modelName,
                baseUrl,
                promptVersion,
                cloudAllowed,
                fakeResponseEnabled,
                apiKey != null && !apiKey.isBlank());
    }

    public record AiSettings(
            String provider,
            String modelName,
            String baseUrl,
            String promptVersion,
            boolean cloudAllowed,
            boolean fakeResponseEnabled,
            boolean apiKeyConfigured) {}
}
