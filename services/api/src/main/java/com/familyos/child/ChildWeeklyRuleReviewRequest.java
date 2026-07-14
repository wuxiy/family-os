package com.familyos.child;

import java.time.LocalDate;
import java.util.List;

public record ChildWeeklyRuleReviewRequest(
        LocalDate weekStart,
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
        ChildRuleExperimentRequest experimentUpdateDraft) {}
