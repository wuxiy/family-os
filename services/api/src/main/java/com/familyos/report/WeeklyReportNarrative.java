package com.familyos.report;

import java.util.List;

public record WeeklyReportNarrative(
        String summary,
        List<String> highlights,
        List<String> attentionPoints,
        List<String> nextWeekSuggestions) {}
