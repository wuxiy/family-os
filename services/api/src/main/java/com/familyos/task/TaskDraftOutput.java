package com.familyos.task;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;
import java.time.LocalTime;

public record TaskDraftOutput(
        String title,
        String description,
        @JsonAlias("due_date")
        LocalDate dueDate,
        @JsonAlias("due_time")
        LocalTime dueTime,
        @JsonAlias("assigned_member_id") Long assignedMemberId,
        @JsonAlias("sensitivity_level") String sensitivityLevel,
        Double confidence,
        @JsonAlias("clarification_question") String clarificationQuestion) {}
