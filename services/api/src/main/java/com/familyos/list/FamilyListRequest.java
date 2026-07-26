package com.familyos.list;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record FamilyListRequest(
        String title,
        @JsonAlias("list_type") String listType,
        @JsonAlias("target_date") LocalDate targetDate,
        @JsonAlias("source_type") String sourceType,
        @JsonAlias("source_draft_key") UUID sourceDraftKey,
        @JsonAlias("sensitivity_level") String sensitivityLevel,
        List<FamilyListItemRequest> items) {}
