package com.familyos.child;

import java.time.LocalDate;
import java.util.List;

public record ChildRegulationReviewRequest(
        Long childMemberId,
        LocalDate windowStart,
        List<String> facts,
        List<String> possibleTriggers,
        String connectionScript,
        String boundaryScript,
        String repairAction,
        String nextObservation,
        String supportNote,
        Double confidence) {}
