package com.familyos.copilot;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;
import java.util.List;

public record ListDraftOutput(
        String title,
        @JsonAlias("list_type") String listType,
        @JsonAlias("target_date") LocalDate targetDate,
        @JsonAlias("sensitivity_level") String sensitivityLevel,
        List<ListDraftItem> items) {}
