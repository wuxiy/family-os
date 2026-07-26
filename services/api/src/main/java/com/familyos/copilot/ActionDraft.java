package com.familyos.copilot;

import com.familyos.task.TaskDraft;

public record ActionDraft(
        String draftKey,
        String intent,
        double confidence,
        String summary,
        TaskDraft taskDraft,
        ListDraft listDraft,
        String question) {}
