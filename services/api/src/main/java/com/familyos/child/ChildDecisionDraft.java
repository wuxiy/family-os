package com.familyos.child;

import com.familyos.task.TaskDraft;
import java.util.List;

public record ChildDecisionDraft(
        Long childMemberId,
        String query,
        List<ChildDecisionSource> sources,
        List<String> facts,
        List<String> possibleReasons,
        String nextActionDescription,
        String suggestedWords,
        String observation,
        double confidence,
        String clarificationQuestion,
        TaskDraft taskDraft) {}
