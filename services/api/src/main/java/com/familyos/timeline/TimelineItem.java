package com.familyos.timeline;

import java.time.LocalDate;

public record TimelineItem(
        LocalDate date,
        String type,
        Long refId,
        String title,
        String summary,
        String href) {}
