package com.familyos.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AiModelGatewayTest {

    private final List<AiModelGateway> gateways = new ArrayList<>();

    @AfterEach
    void stopExecutors() {
        gateways.forEach(AiModelGateway::shutdown);
    }

    @Test
    void timeoutFailuresOpenCircuit() {
        CapturingUsageRecorder recorder = new CapturingUsageRecorder();
        AiModelGateway gateway = gateway(50, 0, 2, 1_000, recorder);
        Function<String, String> slow = prompt -> slowResponse(300);

        assertThatThrownBy(() -> gateway.call("test", "prompt", slow))
                .isInstanceOf(AiModelGateway.AiGatewayException.class)
                .hasMessageContaining("超时");
        assertThatThrownBy(() -> gateway.call("test", "prompt", slow))
                .isInstanceOf(AiModelGateway.AiGatewayException.class)
                .hasMessageContaining("并发");

        waitForSlowCallToFinish();
        assertThatThrownBy(() -> gateway.call("test", "prompt", slow))
                .isInstanceOf(AiModelGateway.AiGatewayException.class)
                .hasMessageContaining("超时");
        assertThatThrownBy(() -> gateway.call("test", "prompt", slow))
                .isInstanceOf(AiModelGateway.AiGatewayException.class)
                .hasMessageContaining("熔断");

        assertThat(recorder.statuses).contains("timeout", "concurrency_limited", "circuit_open");
    }

    @Test
    void rateLimitRejectsWithoutChargingProviderCost() {
        CapturingUsageRecorder recorder = new CapturingUsageRecorder();
        AiModelGateway gateway = gateway(1_000, 1, 5, 1_000, recorder);

        assertThat(gateway.call("test", "prompt", prompt -> "response")).isEqualTo("response");
        assertThatThrownBy(() -> gateway.call("test", "prompt", prompt -> "response"))
                .isInstanceOf(AiModelGateway.AiGatewayException.class)
                .hasMessageContaining("频繁");

        assertThat(recorder.costs.get(0)).isGreaterThan(0d);
        assertThat(recorder.costs.get(1)).isZero();
    }

    @Test
    void configuredInstanceIsGuardedAndExposesItsRateLimit() {
        AiModelGateway gateway = gateway(1_000, 7, 5, 1_000, new CapturingUsageRecorder());

        assertThat(gateway.isGuarded()).isTrue();
        assertThat(gateway.maxRequestsPerMinute()).isEqualTo(7);
        assertThat(AiModelGateway.direct().isGuarded()).isFalse();
    }

    private AiModelGateway gateway(
            long timeoutMs,
            int requestsPerMinute,
            int failureThreshold,
            long circuitOpenMs,
            CapturingUsageRecorder recorder) {
        AiModelGateway gateway = new AiModelGateway(
                timeoutMs, 1, requestsPerMinute, failureThreshold, circuitOpenMs, 0.001, 0.002, recorder);
        gateways.add(gateway);
        return gateway;
    }

    private static String slowResponse(long durationMs) {
        long deadline = System.nanoTime() + durationMs * 1_000_000L;
        while (System.nanoTime() < deadline) {
            try {
                Thread.sleep(10);
            } catch (InterruptedException ignored) {
                // Deliberately continue so the timeout test exercises cancellation.
            }
        }
        return "response";
    }

    private static void waitForSlowCallToFinish() {
        try {
            Thread.sleep(300);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for the timed-out provider call", e);
        }
    }

    private static final class CapturingUsageRecorder extends AiUsageRecorder {
        private final List<String> statuses = new ArrayList<>();
        private final List<Double> costs = new ArrayList<>();

        @Override
        public synchronized void record(
                String operation,
                String status,
                long durationMs,
                long inputTokens,
                long outputTokens,
                double estimatedCostUsd) {
            statuses.add(status);
            costs.add(estimatedCostUsd);
        }
    }
}
