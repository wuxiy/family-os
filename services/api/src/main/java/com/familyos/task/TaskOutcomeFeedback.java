package com.familyos.task;

public record TaskOutcomeFeedback(
        String helpfulness,
        String childResponse,
        String parentJudgment,
        String adjustmentReason,
        String observation) {}
