package com.familyos.child;

import java.time.Instant;

public record ChildGrowthTopic(
        Long id,
        Long familyId,
        Long childMemberId,
        String title,
        String category,
        String description,
        String status,
        Instant createdAt,
        Instant updatedAt) {}
