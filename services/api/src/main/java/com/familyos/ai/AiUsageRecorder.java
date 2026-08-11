package com.familyos.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Records provider usage without putting the remote call or an analytics write
 * on the business transaction. The log fields are intentionally structured so
 * they can be collected by the deployment's log pipeline without exposing the
 * prompt or model response.
 */
@Component
public class AiUsageRecorder {

    private static final Logger log = LoggerFactory.getLogger(AiUsageRecorder.class);

    public void record(
            String operation,
            String status,
            long durationMs,
            long inputTokens,
            long outputTokens,
            double estimatedCostUsd) {
        log.info(
                "ai_usage operation={} status={} durationMs={} inputTokens={} outputTokens={} estimatedCostUsd={}",
                operation,
                status,
                durationMs,
                inputTokens,
                outputTokens,
                String.format(java.util.Locale.ROOT, "%.8f", estimatedCostUsd));
    }
}
