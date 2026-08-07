package com.familyos.report;

import java.time.Instant;
import java.time.LocalDate;

public record WeeklyReport(
        Long id,
        Long familyId,
        LocalDate weekStart,
        WeeklyReportStats stats,
        WeeklyReportNarrative narrative,
        String modelProvider,
        String modelName,
        String promptVersion,
        Instant createdAt,
        Instant updatedAt) {}
