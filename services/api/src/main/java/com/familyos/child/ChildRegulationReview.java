package com.familyos.child;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ChildRegulationReview(
        Long id,
        Long familyId,
        Long childMemberId,
        LocalDate windowStart,
        LocalDate windowEnd,
        List<Long> sourceEpisodeIds,
        List<Long> sourceTaskIds,
        ChildRegulationEvidenceCoverage evidenceCoverage,
        List<String> facts,
        List<String> possibleTriggers,
        String connectionScript,
        String boundaryScript,
        String repairAction,
        String nextObservation,
        String supportNote,
        double confidence,
        Long taskId,
        Instant createdAt,
        Instant updatedAt) {}
