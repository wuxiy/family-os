package com.familyos.child;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ChildWeeklyRuleReview(
        Long id,
        Long familyId,
        Long topicId,
        Long playbookId,
        Integer playbookVersion,
        Long experimentId,
        Instant experimentUpdatedAt,
        LocalDate weekStart,
        LocalDate weekEnd,
        List<Long> sourceEntryIds,
        List<Long> sourceReviewIds,
        List<Long> sourceTaskIds,
        ChildWeeklyEvidenceCoverage evidenceCoverage,
        String summary,
        List<String> observedPatterns,
        List<String> whatWorked,
        List<String> stuckPoints,
        List<String> possibleReasons,
        String decision,
        String decisionReason,
        String nextWeekFocus,
        String nextActionTitle,
        List<String> nextActionSteps,
        ChildRulePlaybookRequest playbookUpdateDraft,
        ChildRuleExperimentRequest experimentUpdateDraft,
        Long taskId,
        Instant createdAt,
        Instant updatedAt) {}
