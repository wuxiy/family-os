package com.familyos.task;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;
import java.time.LocalTime;

public record TaskPatchRequest(
        String title,
        String description,
        @JsonAlias("assigned_member_id") Long assignedMemberId,
        @JsonAlias("due_date") LocalDate dueDate,
        @JsonAlias("due_time") LocalTime dueTime,
        @JsonAlias("sensitivity_level") String sensitivityLevel) {}
