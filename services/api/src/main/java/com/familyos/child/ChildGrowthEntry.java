package com.familyos.child;

import java.time.Instant;
import java.time.LocalDate;

public record ChildGrowthEntry(
        Long id,
        Long familyId,
        Long topicId,
        Long journalId,
        LocalDate entryDate,
        String ruleName,
        String scene,
        String childReaction,
        String parentResponse,
        String outcome,
        String nextObservation,
        String intensity,
        Instant createdAt,
        Instant updatedAt) {}
