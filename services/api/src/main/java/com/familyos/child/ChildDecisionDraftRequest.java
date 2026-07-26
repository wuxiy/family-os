package com.familyos.child;

import com.fasterxml.jackson.annotation.JsonAlias;

public record ChildDecisionDraftRequest(
        Long childMemberId,
        String query,
        @JsonAlias("decision_mode") String decisionMode,
        @JsonAlias("previous_decision_session_id") Long previousDecisionSessionId,
        @JsonAlias("adjustment_reason") String adjustmentReason,
        @JsonAlias("adjustment_observation") String adjustmentObservation) {

    public ChildDecisionDraftRequest(Long childMemberId, String query) {
        this(childMemberId, query, null, null, null, null);
    }
}
