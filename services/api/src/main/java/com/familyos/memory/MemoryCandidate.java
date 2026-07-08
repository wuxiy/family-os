package com.familyos.memory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record MemoryCandidate(
        Long id,
        Long familyId,
        Long sourceSummaryId,
        String sourceType,
        Long sourceId,
        LocalDate journalDate,
        List<Long> sourceJournalIds,
        String title,
        String content,
        String reason,
        String sensitivityLevel,
        String status,
        Instant createdAt,
        Instant updatedAt) {
    public MemoryCandidate(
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
            Instant updatedAt) {
        this(id, familyId, sourceSummaryId, "ai_summary", sourceSummaryId, journalDate, sourceJournalIds,
                title, content, reason, sensitivityLevel, status, createdAt, updatedAt);
    }
}
