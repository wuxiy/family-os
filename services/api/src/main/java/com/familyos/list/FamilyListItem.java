package com.familyos.list;

import java.time.Instant;

public record FamilyListItem(
        Long id,
        Long listId,
        int position,
        String content,
        String quantity,
        String note,
        boolean checked,
        Instant checkedAt,
        Instant createdAt,
        Instant updatedAt) {}
