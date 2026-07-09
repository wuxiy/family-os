package com.familyos.child;

import com.familyos.task.FamilyTask;
import java.util.List;

public record ChildTopicFacts(
        ChildGrowthTopic topic,
        ChildRuleExperiment currentExperiment,
        List<ChildGrowthEntry> recentEntries,
        List<FamilyTask> taskFeedback,
        List<String> patterns,
        List<String> workedResponses,
        List<String> stuckPoints) {}
