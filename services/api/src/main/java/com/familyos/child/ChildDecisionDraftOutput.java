package com.familyos.child;

import java.util.List;

public record ChildDecisionDraftOutput(
        List<String> facts,
        List<String> possibleReasons,
        String nextActionTitle,
        String nextActionDescription,
        String suggestedWords,
        String observation,
        double confidence,
        String clarificationQuestion) {}
