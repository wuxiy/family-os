package com.familyos.child;

import java.time.LocalDate;
import java.util.List;

public record ChildRegulationReviewDraft(
        Long childMemberId,
        LocalDate windowStart,
        LocalDate windowEnd,
        ChildRegulationEvidenceCoverage evidenceCoverage,
        List<String> facts,
        List<String> possibleTriggers,
        String connectionScript,
        String boundaryScript,
        String repairAction,
        String nextObservation,
        String supportNote,
        double confidence,
        List<String> missingEvidence) {}
