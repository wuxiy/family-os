package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

class AiSettingsControllerUnitTest {

    private final CloudPermission cloudPermission = mock(CloudPermission.class);
    private final AiModelGateway aiGateway = mock(AiModelGateway.class);

    @Test
    void settingsExposeDeepSeekRuntimeState() {
        when(cloudPermission.isAllowed()).thenReturn(false);
        when(aiGateway.isGuarded()).thenReturn(true);
        when(aiGateway.maxRequestsPerMinute()).thenReturn(30);
        AiSettingsController controller = new AiSettingsController(
                "deepseek-reasoner",
                "https://api.deepseek.com",
                "v2",
                cloudPermission,
                aiGateway,
                true,
                "  secret  ");

        AiSettingsController.AiSettings settings = controller.settings();

        assertThat(settings.provider()).isEqualTo("deepseek");
        assertThat(settings.modelName()).isEqualTo("deepseek-reasoner");
        assertThat(settings.baseUrl()).isEqualTo("https://api.deepseek.com");
        assertThat(settings.promptVersion()).isEqualTo("v2");
        assertThat(settings.cloudAllowed()).isFalse();
        assertThat(settings.fakeResponseEnabled()).isTrue();
        assertThat(settings.apiKeyConfigured()).isTrue();
        assertThat(settings.gatewayProtected()).isTrue();
        assertThat(settings.gatewayMaxRequestsPerMinute()).isEqualTo(30);
    }

    @Test
    void blankApiKeyIsReportedAsNotConfigured() {
        when(cloudPermission.isAllowed()).thenReturn(true);
        AiSettingsController controller = new AiSettingsController(
                "deepseek-chat",
                "https://api.deepseek.com",
                " v1 ",
                cloudPermission,
                aiGateway,
                false,
                "   ");

        assertThat(controller.settings().apiKeyConfigured()).isFalse();
        assertThat(controller.settings().promptVersion()).isEqualTo("v1");
    }

    @Test
    void blankPromptVersionFallsBackToDefaultV2() {
        when(cloudPermission.isAllowed()).thenReturn(true);
        AiSettingsController controller = new AiSettingsController(
                "deepseek-chat",
                "https://api.deepseek.com",
                " ",
                cloudPermission,
                aiGateway,
                false,
                null);

        assertThat(controller.settings().promptVersion()).isEqualTo("v2");
    }

    @Test
    void updateCloudPermissionPersistsAndReturnsNewState() {
        when(cloudPermission.isAllowed()).thenReturn(false);
        AiSettingsController controller = new AiSettingsController(
                "deepseek-chat",
                "https://api.deepseek.com",
                "v2",
                cloudPermission,
                aiGateway,
                false,
                null);

        AiSettingsController.AiSettings settings =
                controller.updateCloudPermission(new AiSettingsController.CloudPermissionRequest(false));

        verify(cloudPermission).setAllowed(false);
        assertThat(settings.cloudAllowed()).isFalse();
    }
}
