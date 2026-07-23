package com.familyos.child;

import java.time.LocalDate;

public record ChildDecisionSource(
        String sourceType,
        Long sourceId,
        String title,
        String excerpt,
        LocalDate occurredDate,
        String sensitivityLevel,
        String matchedReason) {}
