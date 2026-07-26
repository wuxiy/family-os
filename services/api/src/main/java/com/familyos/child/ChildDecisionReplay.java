package com.familyos.child;

import com.familyos.task.TaskOutcomeFeedback;
import java.time.LocalDate;
import java.util.List;

public record ChildDecisionReplay(
        Long decisionSessionId,
        String query,
        String decisionMode,
        Long previousDecisionSessionId,
        String adjustmentReason,
        String actionTitle,
        String actionStatus,
        Integer feedbackScore,
        String feedbackNote,
        TaskOutcomeFeedback outcomeFeedback,
        LocalDate occurredDate,
        String sensitivityLevel,
        String matchedReason,
        List<ChildDecisionSource> sources) {}
