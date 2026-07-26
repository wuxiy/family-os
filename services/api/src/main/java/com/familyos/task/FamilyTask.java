package com.familyos.task;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record FamilyTask(
        Long id,
        Long familyId,
        String title,
        String description,
        Long assignedMemberId,
        LocalDate dueDate,
        LocalTime dueTime,
        String status,
        String sourceType,
        Long sourceId,
        String sensitivityLevel,
        Integer feedbackScore,
        String feedbackNote,
        TaskOutcomeFeedback outcomeFeedback,
        Instant createdAt,
        Instant updatedAt) {

    public FamilyTask(
            Long id,
            Long familyId,
            String title,
            String description,
            Long assignedMemberId,
            LocalDate dueDate,
            LocalTime dueTime,
            String status,
            String sourceType,
            Long sourceId,
            String sensitivityLevel,
            Integer feedbackScore,
            String feedbackNote,
            Instant createdAt,
            Instant updatedAt) {
        this(id, familyId, title, description, assignedMemberId, dueDate, dueTime, status, sourceType, sourceId,
                sensitivityLevel, feedbackScore, feedbackNote, null, createdAt, updatedAt);
    }
}
