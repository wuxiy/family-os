package com.familyos.journal;

import com.fasterxml.jackson.annotation.JsonAlias;

public record FeedbackRequest(
        String status,
        @JsonAlias("feedback_score") Integer feedbackScore,
        @JsonAlias("feedback_note") String feedbackNote) {}
