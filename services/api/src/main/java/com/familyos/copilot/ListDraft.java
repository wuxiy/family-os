package com.familyos.copilot;

import java.time.LocalDate;
import java.util.List;

public record ListDraft(
        String title,
        String listType,
        LocalDate targetDate,
        String sensitivityLevel,
        List<ListDraftItem> items) {}
