package com.familyos.trip;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record FamilyTrip(
        Long id,
        Long familyId,
        String title,
        String destination,
        LocalDate startDate,
        LocalDate endDate,
        String status,
        String notes,
        String sensitivityLevel,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt,
        List<Long> memberIds,
        List<FamilyTripItineraryItem> itineraryItems,
        List<FamilyTripPreparationList> preparationLists) {}
