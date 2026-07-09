package com.familyos.child;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ChildRuleExperiment(
        Long id,
        Long familyId,
        Long topicId,
        String title,
        String hypothesis,
        List<String> strategySteps,
        String successSignal,
        LocalDate startDate,
        LocalDate endDate,
        String status,
        Long createdFromReviewId,
        Instant createdAt,
        Instant updatedAt) {}
