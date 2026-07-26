package com.familyos.child;

import java.util.List;

public record ChildDecisionContext(
        Long childMemberId,
        String query,
        List<ChildDecisionSource> sources,
        boolean hasMore,
        List<ChildDecisionReplay> previousDecisions) {

    public ChildDecisionContext(Long childMemberId, String query, List<ChildDecisionSource> sources, boolean hasMore) {
        this(childMemberId, query, sources, hasMore, List.of());
    }
}
