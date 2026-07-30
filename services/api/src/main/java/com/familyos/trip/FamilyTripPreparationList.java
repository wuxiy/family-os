package com.familyos.trip;

import java.time.LocalDate;

public record FamilyTripPreparationList(
        Long listId,
        String title,
        String listType,
        LocalDate targetDate,
        String status,
        String sensitivityLevel,
        int completedItemCount,
        int totalItemCount) {}
