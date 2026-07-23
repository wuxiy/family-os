package com.familyos.child;

import java.util.List;

public record ChildDecisionContext(
        Long childMemberId,
        String query,
        List<ChildDecisionSource> sources,
        boolean hasMore) {}
