package com.familyos.trip;

import java.time.LocalDate;
import java.time.LocalTime;

public record FamilyTripItineraryItemPatchRequest(
        LocalDate itemDate,
        LocalTime startTime,
        LocalTime endTime,
        String title,
        String location,
        String notes) {}
