package com.familyos.ai;

import com.familyos.journal.AiSuggestion;
import com.familyos.memory.MemoryCandidate;
import java.util.List;

public record SummaryResult(
        AiSummary summary,
        AiSuggestion suggestion,
        List<MemoryCandidate> candidates) {}
