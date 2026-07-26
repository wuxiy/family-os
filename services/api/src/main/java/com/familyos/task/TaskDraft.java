package com.familyos.task;

import java.time.LocalDate;
import java.time.LocalTime;

public record TaskDraft(
        String title,
        String description,
        LocalDate dueDate,
        LocalTime dueTime,
        Long assignedMemberId,
        String sensitivityLevel,
        String sourceType,
        Long sourceId,
        double confidence,
        String clarificationQuestion,
        TaskDecisionContext decisionContext) {

    public TaskDraft(
            String title,
            String description,
            LocalDate dueDate,
            LocalTime dueTime,
            Long assignedMemberId,
            String sensitivityLevel,
            String sourceType,
            Long sourceId,
            double confidence,
            String clarificationQuestion) {
        this(title, description, dueDate, dueTime, assignedMemberId, sensitivityLevel, sourceType, sourceId,
                confidence, clarificationQuestion, null);
    }
}
