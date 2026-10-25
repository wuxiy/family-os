package com.familyos.list;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record FamilyListTemplateRequest(
        @NotBlank @Size(max = 120) String title,
        @NotBlank String listType,
        List<@NotBlank @Size(max = 200) String> items) {

    public FamilyListTemplateRequest {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
