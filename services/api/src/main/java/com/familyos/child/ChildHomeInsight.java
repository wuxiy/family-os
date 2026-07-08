package com.familyos.child;

public record ChildHomeInsight(
        ChildGrowthTopic topic,
        ChildRuleReview latestReview,
        int recentEntryCount,
        String prompt) {}
