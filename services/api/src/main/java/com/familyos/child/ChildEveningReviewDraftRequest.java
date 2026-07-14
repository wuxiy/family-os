package com.familyos.child;

import java.time.LocalDate;

public record ChildEveningReviewDraftRequest(
        String text,
        LocalDate entryDate) {}
