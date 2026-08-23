package com.familyos.shared.web;

public enum ErrorCode {
    NO_JOURNALS_FOR_DATE(false),
    NO_AI_ELIGIBLE_JOURNALS(false),
    AI_PROVIDER_NOT_CONFIGURED(false),
    AI_CALL_FAILED(true),
    AI_PARSE_FAILED(true),
    NOT_FOUND(false),
    VALIDATION_ERROR(false),
    UNAUTHORIZED(false),
    CLOUD_MODEL_DISABLED(false),
    FORBIDDEN(false),
    JOIN_REQUIRED(false),
    INVITE_UNAVAILABLE(false),
    IDENTITY_ALREADY_BOUND(false),
    TASK_TERMINAL_STATE(false),
    PROVIDER_ERROR(true),
    RATE_LIMITED(false);

    public final boolean retryable;

    ErrorCode(boolean retryable) {
        this.retryable = retryable;
    }
}
