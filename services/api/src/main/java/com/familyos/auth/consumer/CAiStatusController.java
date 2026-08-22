package com.familyos.auth.consumer;

import com.familyos.ai.CloudPermission;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * member 只读 AI 状态：仅返回 UI 必需的展示信息，不暴露管理配置，
 * 不提供 PUT（全局 AI 许可修改仅限 Owner Web 会话）。
 */
@RestController
@RequestMapping("/api/v1/c/ai-status")
@ConditionalOnProperty(prefix = "familyos.c-end", name = "enabled", havingValue = "true")
public class CAiStatusController {

    private final CloudPermission cloudPermission;
    private final String modelName;
    private final boolean providerConfigured;

    public CAiStatusController(
            CloudPermission cloudPermission,
            @Value("${spring.ai.deepseek.chat.options.model:deepseek-chat}") String modelName,
            @Value("${familyos.ai.provider-configured:}") String apiKey) {
        this.cloudPermission = cloudPermission;
        this.modelName = modelName;
        this.providerConfigured = apiKey != null && !apiKey.isBlank();
    }

    public record CMemberAiStatus(boolean cloudAllowed, String provider, String providerDisplayName,
            String modelName, boolean providerConfigured) {}

    @GetMapping
    public CMemberAiStatus status() {
        return new CMemberAiStatus(
                cloudPermission.isAllowed(),
                "deepseek",
                "DeepSeek",
                modelName,
                providerConfigured);
    }
}
