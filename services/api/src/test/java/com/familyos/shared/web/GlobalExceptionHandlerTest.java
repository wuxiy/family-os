package com.familyos.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MissingServletRequestParameterException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void missingRequestParameterReturnsValidationError() {
        var response = handler.handleBadRequest(new MissingServletRequestParameterException("date", "LocalDate"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("VALIDATION_ERROR");
        assertThat(response.getBody().message()).isEqualTo("date 不能为空");
        assertThat(response.getBody().retryable()).isFalse();
    }

    @Test
    void businessExceptionKeepsMappedStatus() {
        var response = handler.handleBusiness(new BusinessException(ErrorCode.NOT_FOUND, "不存在"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("NOT_FOUND");
    }

    @Test
    void unconfiguredAiProviderReturnsBadRequest() {
        var response = handler.handleBusiness(
                new BusinessException(ErrorCode.AI_PROVIDER_NOT_CONFIGURED, "AI Provider 未配置"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("AI_PROVIDER_NOT_CONFIGURED");
        assertThat(response.getBody().retryable()).isFalse();
    }
}
