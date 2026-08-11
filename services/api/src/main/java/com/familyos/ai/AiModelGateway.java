package com.familyos.ai;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Process-local guard around a remote model call.
 *
 * The services assemble their database context first and call this gateway
 * before any write transaction starts. This keeps a slow provider from holding
 * a JDBC connection while still giving every call the same timeout, rate
 * limit, circuit breaker, and usage accounting behavior.
 */
@Component
public class AiModelGateway {

    private static final AiModelGateway DIRECT = new AiModelGateway();

    private final Duration timeout;
    private final int maxRequestsPerMinute;
    private final int failureThreshold;
    private final Duration circuitOpenDuration;
    private final double inputCostPerThousandTokens;
    private final double outputCostPerThousandTokens;
    private final ExecutorService executor;
    private final AiUsageRecorder usageRecorder;
    private final AtomicInteger consecutiveFailures = new AtomicInteger();
    private final Deque<Instant> requestWindow = new ArrayDeque<>();
    private final boolean passthrough;
    private volatile Instant circuitOpenUntil = Instant.MIN;

    @Autowired
    public AiModelGateway(
            @Value("${familyos.ai.gateway.timeout-ms:30000}") long timeoutMs,
            @Value("${familyos.ai.gateway.max-concurrent:4}") int maxConcurrent,
            @Value("${familyos.ai.gateway.max-requests-per-minute:30}") int maxRequestsPerMinute,
            @Value("${familyos.ai.gateway.circuit-breaker.failure-threshold:5}") int failureThreshold,
            @Value("${familyos.ai.gateway.circuit-breaker.open-ms:30000}") long circuitOpenMs,
            @Value("${familyos.ai.gateway.usage.input-cost-per-1k-usd:0.00027}") double inputCostPerThousandTokens,
            @Value("${familyos.ai.gateway.usage.output-cost-per-1k-usd:0.0011}") double outputCostPerThousandTokens,
            AiUsageRecorder usageRecorder) {
        this(
                timeoutMs,
                maxConcurrent,
                maxRequestsPerMinute,
                failureThreshold,
                circuitOpenMs,
                inputCostPerThousandTokens,
                outputCostPerThousandTokens,
                usageRecorder,
                false);
    }

    private AiModelGateway() {
        this(0, 1, 0, 1, 0, 0, 0, new AiUsageRecorder(), true);
    }

    private AiModelGateway(
            long timeoutMs,
            int maxConcurrent,
            int maxRequestsPerMinute,
            int failureThreshold,
            long circuitOpenMs,
            double inputCostPerThousandTokens,
            double outputCostPerThousandTokens,
            AiUsageRecorder usageRecorder,
            boolean passthrough) {
        this.timeout = Duration.ofMillis(Math.max(timeoutMs, 1));
        int permits = Math.max(maxConcurrent, 1);
        this.maxRequestsPerMinute = Math.max(maxRequestsPerMinute, 0);
        this.failureThreshold = Math.max(failureThreshold, 1);
        this.circuitOpenDuration = Duration.ofMillis(Math.max(circuitOpenMs, 0));
        this.inputCostPerThousandTokens = Math.max(inputCostPerThousandTokens, 0);
        this.outputCostPerThousandTokens = Math.max(outputCostPerThousandTokens, 0);
        this.usageRecorder = usageRecorder;
        this.passthrough = passthrough;
        this.executor = passthrough
                ? null
                : new ThreadPoolExecutor(
                        permits,
                        permits,
                        0L,
                        TimeUnit.MILLISECONDS,
                        new SynchronousQueue<>(),
                        runnable -> {
                            Thread thread = new Thread(runnable, "familyos-ai-gateway");
                            thread.setDaemon(true);
                            return thread;
                        },
                        new ThreadPoolExecutor.AbortPolicy());
    }

    public static AiModelGateway direct() {
        return DIRECT;
    }

    public boolean isGuarded() {
        return !passthrough;
    }

    public int maxRequestsPerMinute() {
        return maxRequestsPerMinute;
    }

    public String call(String operation, String prompt, Function<String, String> delegate) {
        if (passthrough) {
            return delegate.apply(prompt);
        }

        if (isCircuitOpen()) {
            record(operation, "circuit_open", prompt, null, 0);
            throw new AiGatewayException("AI 熔断器已打开，请稍后重试");
        }
        if (!reserveRateSlot()) {
            record(operation, "rate_limited", prompt, null, 0);
            throw new AiGatewayException("AI 请求过于频繁，请稍后重试");
        }
        long started = System.nanoTime();
        Future<String> future;
        try {
            // A zero-capacity queue is intentional: calls that are still running
            // after the caller times out continue to occupy a worker and cannot
            // silently push actual provider concurrency above the configured cap.
            future = executor.submit(() -> delegate.apply(prompt));
        } catch (RejectedExecutionException e) {
            record(operation, "concurrency_limited", prompt, null, 0);
            throw new AiGatewayException("AI 请求并发已达上限，请稍后重试");
        }

        try {
            String response = future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (response == null || response.isBlank()) {
                throw new AiGatewayException("AI 返回为空");
            }
            consecutiveFailures.set(0);
            record(operation, "success", prompt, response, elapsedMs(started));
            return response;
        } catch (TimeoutException e) {
            future.cancel(true);
            registerFailure();
            record(operation, "timeout", prompt, null, elapsedMs(started));
            throw new AiGatewayException("AI 调用超时（" + timeout.toMillis() + "ms）", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            registerFailure();
            record(operation, "interrupted", prompt, null, elapsedMs(started));
            throw new AiGatewayException("AI 调用被中断", e);
        } catch (Exception e) {
            registerFailure();
            record(operation, "failed", prompt, null, elapsedMs(started));
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new AiGatewayException("AI 调用失败: " + cause.getMessage(), cause);
        }
    }

    private boolean isCircuitOpen() {
        Instant until = circuitOpenUntil;
        if (until.equals(Instant.MIN)) {
            return false;
        }
        if (Instant.now().isBefore(until)) {
            return true;
        }
        circuitOpenUntil = Instant.MIN;
        consecutiveFailures.set(0);
        return false;
    }

    private boolean reserveRateSlot() {
        if (maxRequestsPerMinute == 0) {
            return true;
        }
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(60);
        synchronized (requestWindow) {
            while (!requestWindow.isEmpty() && requestWindow.peekFirst().isBefore(cutoff)) {
                requestWindow.removeFirst();
            }
            if (requestWindow.size() >= maxRequestsPerMinute) {
                return false;
            }
            requestWindow.addLast(now);
            return true;
        }
    }

    private void registerFailure() {
        int failures = consecutiveFailures.incrementAndGet();
        if (failures >= failureThreshold) {
            circuitOpenUntil = Instant.now().plus(circuitOpenDuration);
        }
    }

    private void record(String operation, String status, String prompt, String response, long durationMs) {
        long inputTokens = estimateTokens(prompt);
        long outputTokens = estimateTokens(response);
        boolean providerAttempted = !status.equals("rate_limited")
                && !status.equals("circuit_open")
                && !status.equals("concurrency_limited");
        double estimatedCost = providerAttempted
                ? inputTokens / 1000d * inputCostPerThousandTokens
                        + outputTokens / 1000d * outputCostPerThousandTokens
                : 0;
        usageRecorder.record(operation, status, durationMs, inputTokens, outputTokens, estimatedCost);
    }

    private static long estimateTokens(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        // A conservative, provider-independent estimate for structured usage logs.
        return Math.max(1, (value.codePointCount(0, value.length()) + 3L) / 4L);
    }

    private static long elapsedMs(long started) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
    }

    @jakarta.annotation.PreDestroy
    void shutdown() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    public static class AiGatewayException extends RuntimeException {
        public AiGatewayException(String message) {
            super(message);
        }

        public AiGatewayException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
