package com.familyos.task;

import com.fasterxml.jackson.annotation.JsonAlias;

public record TaskFeedbackRequest(
        @JsonAlias("feedback_score") Integer feedbackScore,
        @JsonAlias("feedback_note") String feedbackNote,
        @JsonAlias("outcome_feedback") TaskOutcomeFeedback outcomeFeedback) {

    public TaskFeedbackRequest(Integer feedbackScore, String feedbackNote) {
        this(feedbackScore, feedbackNote, null);
    }
}
