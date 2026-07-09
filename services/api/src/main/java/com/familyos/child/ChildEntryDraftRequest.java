package com.familyos.child;

import java.time.LocalDate;

public record ChildEntryDraftRequest(
        Long topicId,
        String text,
        LocalDate entryDate) {}
