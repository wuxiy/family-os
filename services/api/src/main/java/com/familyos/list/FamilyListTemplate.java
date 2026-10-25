package com.familyos.list;

import java.time.Instant;
import java.util.List;

public record FamilyListTemplate(
        Long id,
        Long familyId,
        String title,
        String listType,
        List<String> items,
        Instant createdAt,
        Instant updatedAt) {
}
