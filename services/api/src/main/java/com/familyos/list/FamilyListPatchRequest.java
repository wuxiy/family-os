package com.familyos.list;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;

public record FamilyListPatchRequest(
        String title,
        @JsonAlias("list_type") String listType,
        @JsonAlias("target_date") LocalDate targetDate,
        @JsonAlias("sensitivity_level") String sensitivityLevel) {}
