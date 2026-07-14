package com.familyos.child;

public record ChildEveningReviewDraft(
        ChildEntryDraft entryDraft,
        ChildRulePlaybookRequest playbookUpdateDraft,
        String decisionSuggestion,
        String tonightActionFeedbackPrompt) {}
