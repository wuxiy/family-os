package com.familyos.child;

import java.time.Instant;
import java.util.List;

public record ChildRulePlaybook(
        Long id,
        Long familyId,
        Long topicId,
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
        String status,
        Integer version,
        Long createdFromReviewId,
        Instant createdAt,
        Instant updatedAt) {}
