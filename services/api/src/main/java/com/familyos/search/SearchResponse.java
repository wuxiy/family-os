package com.familyos.search;

import java.util.List;

public record SearchResponse(String query, List<SearchItem> items) {
}
