package com.familyos.child;

public record ChildRulePlaybookDraftRequest(
        Long reviewId,
        Long experimentId,
        Integer days) {}
