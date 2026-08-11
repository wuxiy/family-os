package com.familyos.ai;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai/settings")
public class AiSettingsController {
    private final String modelName;
    private final String baseUrl;
    private final String promptVersion;
    private final CloudPermission cloudPermission;
    private final AiModelGateway aiGateway;
    private final boolean fakeResponseEnabled;
    private final String apiKey;

    public AiSettingsController(
            @Value("${spring.ai.deepseek.chat.options.model:deepseek-chat}") String modelName,
            @Value("${spring.ai.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${familyos.ai.prompt.daily-summary.version:v2}") String promptVersion,
            CloudPermission cloudPermission,
            AiModelGateway aiGateway,
            @Value("${familyos.ai.fake-response.enabled:false}") boolean fakeResponseEnabled,
            @Value("${familyos.ai.provider-configured:}") String apiKey) {
        this.modelName = modelName;
        this.baseUrl = baseUrl;
        this.promptVersion = PromptLoader.normalizeVersion(promptVersion);
        this.cloudPermission = cloudPermission;
        this.aiGateway = aiGateway;
        this.fakeResponseEnabled = fakeResponseEnabled;
        this.apiKey = apiKey;
    }

    @GetMapping
    public AiSettings settings() {
        return currentSettings();
    }

    /**
     * Runtime cloud-AI permission toggle. Stored per family; takes effect
     * immediately across all AI entry points.
     */
    @PutMapping("/cloud-permission")
    public AiSettings updateCloudPermission(@Valid @RequestBody CloudPermissionRequest request) {
        cloudPermission.setAllowed(request.allowed());
        return currentSettings();
    }

    private AiSettings currentSettings() {
        return new AiSettings(
                "deepseek",
                modelName,
                baseUrl,
                promptVersion,
                cloudPermission.isAllowed(),
                fakeResponseEnabled,
                apiKey != null && !apiKey.isBlank(),
                aiGateway.isGuarded(),
                aiGateway.maxRequestsPerMinute());
    }

    public record CloudPermissionRequest(@NotNull Boolean allowed) {}

    public record AiSettings(
            String provider,
            String modelName,
            String baseUrl,
            String promptVersion,
            boolean cloudAllowed,
            boolean fakeResponseEnabled,
            boolean apiKeyConfigured,
            boolean gatewayProtected,
            int gatewayMaxRequestsPerMinute) {}
}
