package com.familyos.child;

import java.time.LocalDate;
import java.util.List;

public record ChildRegulationEpisodeRequest(
        Long childMemberId,
        LocalDate episodeDate,
        String content,
        String trigger,
        List<String> observedSignals,
        String parentFirstResponse,
        String boundaryUsed,
        String repairAttempt,
        String recoveryOutcome,
        String intensity,
        Boolean aiAllowed,
        Boolean memoryCandidateAllowed,
        String sensitivityLevel) {}
