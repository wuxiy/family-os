package com.familyos.child;

import java.util.List;

public record ChildRegulationReviewOutput(
        List<String> facts,
        List<String> possibleTriggers,
        String connectionScript,
        String boundaryScript,
        String repairAction,
        String nextObservation,
        String supportNote,
        double confidence,
        List<String> missingEvidence) {}
