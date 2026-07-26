package com.familyos.list;

public record FamilyListItemPatchRequest(
        String content,
        String quantity,
        String note,
        Integer position,
        Boolean checked) {}
