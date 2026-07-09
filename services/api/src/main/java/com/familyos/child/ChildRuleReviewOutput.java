package com.familyos.child;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.util.List;

public record ChildRuleReviewOutput(
        String summary,
        @JsonAlias("possible_reasons") List<String> possibleReasons,
        @JsonAlias("what_worked") List<String> whatWorked,
        @JsonAlias("what_to_adjust") List<String> whatToAdjust,
        @JsonAlias("tomorrow_action") TomorrowAction tomorrowAction,
        String decision,
        @JsonAlias("decision_reason") String decisionReason,
        @JsonAlias("risk_flags") List<String> riskFlags) {
    public record TomorrowAction(
            String title,
            List<String> steps) {}
}
