package com.familyos.child;

import java.util.List;

public record ChildRegulationEvidenceCoverage(
        int episodeCount,
        int taskFeedbackCount,
        int excludedPrivateEpisodeCount,
        List<String> missingEvidence) {}
