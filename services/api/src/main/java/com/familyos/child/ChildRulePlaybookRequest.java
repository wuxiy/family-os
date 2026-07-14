package com.familyos.child;

import java.util.List;

public record ChildRulePlaybookRequest(
        Long experimentId,
        String title,
        String goal,
        String scenario,
        List<String> actionSteps,
        List<String> scripts,
        List<String> avoidances,
        List<String> fallbackSteps,
        String successSignal,
        String evidenceSummary,
        Long createdFromReviewId) {}
