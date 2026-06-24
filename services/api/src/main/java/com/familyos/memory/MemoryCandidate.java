package com.familyos.memory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record MemoryCandidate(
        Long id,
        Long familyId,
        Long sourceSummaryId,
        LocalDate journalDate,
        List<Long> sourceJournalIds,
        String title,
        String content,
        String reason,
        String sensitivityLevel,
        String status,
        Instant createdAt,
        Instant updatedAt) {}
