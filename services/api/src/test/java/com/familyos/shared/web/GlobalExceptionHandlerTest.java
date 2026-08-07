package com.familyos.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import cn.dev33.satoken.exception.SaTokenException;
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

    @Test
    void saTokenExceptionReturnsUnauthorized() {
        var response = handler.handleSaToken(new SaTokenException("not logged in"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("UNAUTHORIZED");
        assertThat(response.getBody().retryable()).isFalse();
    }

    @Test
    void unknownExceptionNeverLeaksInternalDetails() {
        var response = handler.handleOther(new IllegalStateException("sensitive sql detail: duplicate key"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(response.getBody().message()).doesNotContain("sensitive");
        assertThat(response.getBody().message()).isEqualTo("服务器开小差了，请稍后重试");
    }

    @Test
    void retryableAiFailuresReturnBadGateway() {
        var callFailed = handler.handleBusiness(new BusinessException(ErrorCode.AI_CALL_FAILED, "模型调用失败"));
        var parseFailed = handler.handleBusiness(new BusinessException(ErrorCode.AI_PARSE_FAILED, "模型解析失败"));

        assertThat(callFailed.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(callFailed.getBody()).isNotNull();
        assertThat(callFailed.getBody().code()).isEqualTo("AI_CALL_FAILED");
        assertThat(callFailed.getBody().retryable()).isTrue();

        assertThat(parseFailed.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(parseFailed.getBody()).isNotNull();
        assertThat(parseFailed.getBody().code()).isEqualTo("AI_PARSE_FAILED");
        assertThat(parseFailed.getBody().retryable()).isTrue();
    }
}
