package com.familyos.child;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;

public record ChildGrowthEntryRequest(
        @JsonAlias("topic_id") Long topicId,
        @JsonAlias("entry_date") LocalDate entryDate,
        String content,
        @JsonAlias("rule_name") String ruleName,
        String scene,
        @JsonAlias("child_reaction") String childReaction,
        @JsonAlias("parent_response") String parentResponse,
        String outcome,
        @JsonAlias("next_observation") String nextObservation,
        String intensity,
        @JsonAlias("ai_allowed") Boolean aiAllowed,
        @JsonAlias("memory_candidate_allowed") Boolean memoryCandidateAllowed,
        @JsonAlias("sensitivity_level") String sensitivityLevel) {}
