package com.familyos.copilot;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.familyos.task.TaskDraftOutput;

public record ActionDraftOutput(
        String intent,
        Double confidence,
        String summary,
        @JsonAlias("task_draft") TaskDraftOutput taskDraft,
        @JsonAlias("list_draft") ListDraftOutput listDraft,
        String question) {}
