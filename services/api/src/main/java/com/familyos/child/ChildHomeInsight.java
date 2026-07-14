package com.familyos.child;

import java.time.LocalDate;

public record ChildHomeInsight(
        ChildGrowthTopic topic,
        ChildRuleExperiment currentExperiment,
        ChildRuleReview latestReview,
        int recentEntryCount,
        String prompt,
        boolean weeklyReviewDue,
        LocalDate dueWeekStart,
        int weeklyReviewDueCount) {}
