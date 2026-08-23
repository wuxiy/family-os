package com.familyos.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.familyos.wechat.CEndProperties;
import org.junit.jupiter.api.Test;

class FeatureControllerUnitTest {

    @Test
    void featuresExposeCEndDisabledByDefault() {
        FeatureController controller = new FeatureController(new CEndProperties());
        assertThat(controller.features().cEndEnabled()).isFalse();
    }

    @Test
    void featuresExposeCEndEnabledWhenConfigured() {
        CEndProperties properties = new CEndProperties();
        properties.setEnabled(true);
        FeatureController controller = new FeatureController(properties);
        assertThat(controller.features().cEndEnabled()).isTrue();
    }
}
