package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AiModelGatewaySpringContextTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(AiUsageRecorder.class)
            .withBean(AiModelGateway.class)
            .withPropertyValues("familyos.ai.gateway.max-requests-per-minute=1");

    @Test
    void springSelectsTheGuardedProductionConstructor() {
        contextRunner.run(context -> {
            AiModelGateway gateway = context.getBean(AiModelGateway.class);

            assertThat(gateway.isGuarded()).isTrue();
            assertThat(gateway.maxRequestsPerMinute()).isEqualTo(1);
            gateway.shutdown();
        });
    }
}
