package com.familyos.task;

import com.fasterxml.jackson.annotation.JsonAlias;

public record TaskDecisionContext(
        @JsonAlias("confirmation_key") String confirmationKey,
        @JsonAlias("child_member_id") Long childMemberId,
        String query,
        @JsonAlias("decision_mode") String decisionMode,
        @JsonAlias("previous_decision_session_id") Long previousDecisionSessionId,
        @JsonAlias("adjustment_reason") String adjustmentReason,
        @JsonAlias("adjustment_observation") String adjustmentObservation) {}
