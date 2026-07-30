package com.familyos.trip;

import java.time.LocalDate;
import java.util.List;

public record FamilyTripPatchRequest(
        String title,
        String destination,
        LocalDate startDate,
        LocalDate endDate,
        String notes,
        String sensitivityLevel,
        List<Long> memberIds) {}
