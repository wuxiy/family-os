package com.familyos.ai;

import java.time.Instant;
import java.time.LocalDate;

public record AiSummary(
        Long id,
        Long familyId,
        LocalDate journalDate,
        DailySummaryOutput output,
        String modelProvider,
        String modelName,
        String promptVersion,
        boolean stale,
        Instant createdAt,
        Instant updatedAt) {}
