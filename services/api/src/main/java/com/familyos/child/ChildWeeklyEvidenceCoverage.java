package com.familyos.child;

import java.util.List;

public record ChildWeeklyEvidenceCoverage(
        int entryCount,
        int taskFeedbackCount,
        int dailyReviewCount,
        int excludedPrivateEntryCount,
        List<String> missingEvidence) {}
