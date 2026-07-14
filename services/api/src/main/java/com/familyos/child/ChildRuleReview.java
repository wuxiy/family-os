package com.familyos.child;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ChildRuleReview(
        Long id,
        Long familyId,
        Long topicId,
        LocalDate reviewDate,
        List<Long> sourceEntryIds,
        String summary,
        List<String> possibleReasons,
        List<String> whatWorked,
        List<String> whatToAdjust,
        String tomorrowActionTitle,
        List<String> tomorrowActionSteps,
        Long experimentId,
        String decision,
        String decisionReason,
        Long playbookId,
        String playbookUpdateSummary,
        Long taskId,
        Instant createdAt,
        Instant updatedAt) {}
