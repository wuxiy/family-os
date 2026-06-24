package com.familyos.journal;

import java.time.LocalDate;

public record JournalDayStatus(
        LocalDate date,
        int journalCount,
        boolean recorded) {}
