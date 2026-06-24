package com.familyos.ai;

import java.util.List;

public record DailySummaryOutput(
        String summary,
        List<String> positiveSignals,
        List<String> attentionPoints,
        TomorrowAction tomorrowAction,
        List<MemoryCandidate> memoryCandidates,
        List<RiskFlag> riskFlags) {

    public record TomorrowAction(
            String title,
            String reason,
            List<String> steps,
            String suggestedWords) {}

    public record MemoryCandidate(
            String title,
            String content,
            String reason,
            String sensitivity,
            List<Long> sourceJournalIds) {}

    public record RiskFlag(
            String level,
            String message,
            String boundary) {}
}
