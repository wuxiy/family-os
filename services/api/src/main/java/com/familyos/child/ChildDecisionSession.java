package com.familyos.child;

import java.time.Instant;
import java.util.List;

public record ChildDecisionSession(
        Long id,
        Long familyId,
        Long childMemberId,
        String query,
        String decisionMode,
        List<ChildDecisionSource> sourceSnapshot,
        Long previousDecisionSessionId,
        String adjustmentReason,
        String adjustmentObservation,
        String confirmationKey,
        Long confirmedTaskId,
        Instant createdAt,
        Instant updatedAt) {}
