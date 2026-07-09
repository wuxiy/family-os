package com.familyos.child;

public record ChildHomeInsight(
        ChildGrowthTopic topic,
        ChildRuleExperiment currentExperiment,
        ChildRuleReview latestReview,
        int recentEntryCount,
        String prompt) {}
