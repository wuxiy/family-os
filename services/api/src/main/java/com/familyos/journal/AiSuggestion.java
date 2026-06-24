package com.familyos.journal;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record AiSuggestion(
        Long id,
        Long familyId,
        Long sourceSummaryId,
        LocalDate forDate,
        String title,
        String reason,
        List<String> steps,
        String suggestedWords,
        String status,
        Integer feedbackScore,
        String feedbackNote,
        Instant createdAt,
        Instant updatedAt) {}
