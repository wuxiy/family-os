package com.familyos.task;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record TaskRequest(
        String title,
        String description,
        @JsonAlias("assigned_member_id") Long assignedMemberId,
        @JsonAlias("due_date") LocalDate dueDate,
        @JsonAlias("due_time") LocalTime dueTime,
        @JsonAlias("source_type") String sourceType,
        @JsonAlias("source_id") Long sourceId,
        @JsonAlias("sensitivity_level") String sensitivityLevel,
        @JsonAlias("source_draft_key") UUID sourceDraftKey,
        @JsonAlias("decision_context") TaskDecisionContext decisionContext) {

    public TaskRequest(
            String title,
            String description,
            Long assignedMemberId,
            LocalDate dueDate,
            LocalTime dueTime,
            String sourceType,
            Long sourceId,
            String sensitivityLevel) {
        this(title, description, assignedMemberId, dueDate, dueTime, sourceType, sourceId, sensitivityLevel, null, null);
    }

    public TaskRequest(
            String title,
            String description,
            Long assignedMemberId,
            LocalDate dueDate,
            LocalTime dueTime,
            String sourceType,
            Long sourceId,
            String sensitivityLevel,
            TaskDecisionContext decisionContext) {
        this(title, description, assignedMemberId, dueDate, dueTime, sourceType, sourceId, sensitivityLevel, null,
                decisionContext);
    }
}
