package com.familyos.trip;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record FamilyTripItineraryItem(
        Long id,
        Long tripId,
        LocalDate itemDate,
        LocalTime startTime,
        LocalTime endTime,
        int position,
        String title,
        String location,
        String notes,
        Instant createdAt,
        Instant updatedAt) {}
