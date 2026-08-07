package com.familyos.report;

public record WeeklyReportStats(
        int journalDays,
        int journalEntries,
        int tasksCompleted,
        int tasksSkipped,
        int memoriesConfirmed,
        int childRuleReviews) {}
