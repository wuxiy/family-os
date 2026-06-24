package com.familyos.family;

import java.time.Instant;
import java.time.LocalDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("family_members")
public record Member(
        @Id Long id,
        Long familyId,
        String displayName,
        String role,
        LocalDate birthDate,
        String notes,
        Instant createdAt,
        Instant updatedAt) {}
