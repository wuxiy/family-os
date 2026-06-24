package com.familyos.memory;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;
import java.util.List;

public record MemoryUpdateRequest(
        String title,
        String content,
        List<String> tags,
        @JsonAlias("occurred_date") LocalDate occurredDate,
        @JsonAlias("sensitivity_level") String sensitivityLevel) {}
