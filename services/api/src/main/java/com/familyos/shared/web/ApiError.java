package com.familyos.shared.web;

public record ApiError(String code, String message, boolean retryable) {}
