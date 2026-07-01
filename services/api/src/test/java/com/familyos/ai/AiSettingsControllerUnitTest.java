package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AiSettingsControllerUnitTest {

    @Test
    void settingsExposeDeepSeekRuntimeState() {
        AiSettingsController controller = new AiSettingsController(
                "deepseek-reasoner",
                "https://api.deepseek.com",
                "v2",
                false,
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
    }

    @Test
    void blankApiKeyIsReportedAsNotConfigured() {
        AiSettingsController controller = new AiSettingsController(
                "deepseek-chat",
                "https://api.deepseek.com",
                " v1 ",
                true,
                false,
                "   ");

        assertThat(controller.settings().apiKeyConfigured()).isFalse();
        assertThat(controller.settings().promptVersion()).isEqualTo("v1");
    }

    @Test
    void blankPromptVersionFallsBackToDefaultV2() {
        AiSettingsController controller = new AiSettingsController(
                "deepseek-chat",
                "https://api.deepseek.com",
                " ",
                true,
                false,
                null);

        assertThat(controller.settings().promptVersion()).isEqualTo("v2");
    }
}
