package com.familyos.child;

import java.time.LocalDate;
import java.util.List;

public record ChildRuleExperimentRequest(
        String title,
        String hypothesis,
        List<String> strategySteps,
        String successSignal,
        LocalDate startDate,
        LocalDate endDate,
        Long createdFromReviewId) {}
