package com.familyos.memory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record FamilyMemory(
        Long id,
        Long familyId,
        Long sourceCandidateId,
        String title,
        String content,
        List<String> tags,
        LocalDate occurredDate,
        String sensitivityLevel,
        Instant createdAt,
        Instant updatedAt) {}
