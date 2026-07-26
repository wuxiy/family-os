package com.familyos.copilot;

import com.fasterxml.jackson.annotation.JsonAlias;

public record ActionDraftRequest(
        String input,
        @JsonAlias("preferred_type") String preferredType) {}
