package com.familyos.search;

/**
 * Read-only search hit over existing family tables. Journals marked
 * sensitive never carry title/snippet text; the date is the only payload.
 */
public record SearchItem(
        String type,
        Long id,
        String title,
        String snippet,
        String date,
        String sensitivityLevel) {
}
