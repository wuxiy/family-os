package com.familyos.child;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.util.List;

public record ChildEntryDraftOutput(
        @JsonAlias("rule_name") String ruleName,
        String scene,
        @JsonAlias("child_reaction") String childReaction,
        @JsonAlias("parent_response") String parentResponse,
        String outcome,
        @JsonAlias("next_observation") String nextObservation,
        String intensity,
        Double confidence,
        @JsonAlias("missing_fields") List<String> missingFields) {}
