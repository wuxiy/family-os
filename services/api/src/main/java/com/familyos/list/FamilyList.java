package com.familyos.list;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record FamilyList(
        Long id,
        Long familyId,
        String title,
        String listType,
        LocalDate targetDate,
        String status,
        String sourceType,
        UUID sourceDraftKey,
        String sensitivityLevel,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt,
        List<FamilyListItem> items) {}
