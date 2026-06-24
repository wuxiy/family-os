package com.familyos.family;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("families")
public record Family(
        @Id Long id,
        String name,
        String timezone,
        Instant createdAt,
        Instant updatedAt) {}
