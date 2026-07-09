package com.familyos.child;

import java.util.List;

public record ChildEntryDraft(
        ChildGrowthEntryRequest draft,
        double confidence,
        List<String> missingFields) {}
