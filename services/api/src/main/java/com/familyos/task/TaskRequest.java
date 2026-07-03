package com.familyos.task;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;
import java.time.LocalTime;

public record TaskRequest(
        String title,
        String description,
        @JsonAlias("assigned_member_id") Long assignedMemberId,
        @JsonAlias("due_date") LocalDate dueDate,
        @JsonAlias("due_time") LocalTime dueTime,
        @JsonAlias("source_type") String sourceType,
        @JsonAlias("source_id") Long sourceId,
        @JsonAlias("sensitivity_level") String sensitivityLevel) {}
