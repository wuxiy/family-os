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
    CLOUD_MODEL_DISABLED(false);

    public final boolean retryable;

    ErrorCode(boolean retryable) {
        this.retryable = retryable;
    }
}
