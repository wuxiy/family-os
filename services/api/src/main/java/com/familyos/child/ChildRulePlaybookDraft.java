package com.familyos.child;

import java.util.List;

public record ChildRulePlaybookDraft(
        ChildRulePlaybookRequest draft,
        ChildTonightAction tonightAction,
        Double confidence,
        List<String> missingEvidence) {}
