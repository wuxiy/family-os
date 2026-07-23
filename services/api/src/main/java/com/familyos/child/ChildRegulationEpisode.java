package com.familyos.child;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ChildRegulationEpisode(
        Long id,
        Long familyId,
        Long childMemberId,
        Long journalId,
        LocalDate episodeDate,
        String trigger,
        List<String> observedSignals,
        String parentFirstResponse,
        String boundaryUsed,
        String repairAttempt,
        String recoveryOutcome,
        String intensity,
        Instant createdAt,
        Instant updatedAt) {}
