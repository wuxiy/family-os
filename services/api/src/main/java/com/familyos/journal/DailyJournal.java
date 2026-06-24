package com.familyos.journal;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record DailyJournal(
        Long id,
        Long familyId,
        Long authorMemberId,
        LocalDate journalDate,
        String content,
        List<Long> involvedMemberIds,
        List<String> tags,
        String mood,
        boolean hasConflict,
        String memorableMoment,
        String tomorrowAttention,
        String sensitivityLevel,
        boolean aiAllowed,
        boolean memoryCandidateAllowed,
        Instant createdAt,
        Instant updatedAt) {}
