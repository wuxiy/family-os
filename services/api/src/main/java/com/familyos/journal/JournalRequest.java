package com.familyos.journal;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;
import java.util.List;

public record JournalRequest(
        @JsonAlias("journal_date") LocalDate journalDate,
        @JsonAlias("author_member_id") Long authorMemberId,
        String content,
        @JsonAlias("involved_member_ids") List<Long> involvedMemberIds,
        List<String> tags,
        String mood,
        @JsonAlias("has_conflict") Boolean hasConflict,
        @JsonAlias("memorable_moment") String memorableMoment,
        @JsonAlias("tomorrow_attention") String tomorrowAttention,
        @JsonAlias("sensitivity_level") String sensitivityLevel,
        @JsonAlias("ai_allowed") Boolean aiAllowed,
        @JsonAlias("memory_candidate_allowed") Boolean memoryCandidateAllowed) {}
