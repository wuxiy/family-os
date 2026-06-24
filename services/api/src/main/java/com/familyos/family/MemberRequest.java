package com.familyos.family;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;

public record MemberRequest(
        @JsonAlias("display_name") String displayName,
        String role,
        @JsonAlias("birth_date") LocalDate birthDate,
        String notes) {}
