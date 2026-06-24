package com.familyos.shared.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> handleBusiness(BusinessException ex) {
        ErrorCode code = ex.code();
        HttpStatus status = switch (code) {
            case UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case AI_CALL_FAILED, AI_PARSE_FAILED -> HttpStatus.BAD_GATEWAY;
            case VALIDATION_ERROR, NO_JOURNALS_FOR_DATE, NO_AI_ELIGIBLE_JOURNALS,
                    CLOUD_MODEL_DISABLED, AI_PROVIDER_NOT_CONFIGURED ->
                    HttpStatus.BAD_REQUEST;
        };
        return ResponseEntity.status(status)
                .body(new ApiError(code.name(), ex.getMessage(), code.retryable));
    }

    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class,
            MethodArgumentNotValidException.class
    })
    public ResponseEntity<ApiError> handleBadRequest(Exception ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(
                        ErrorCode.VALIDATION_ERROR.name(),
                        validationMessage(ex),
                        ErrorCode.VALIDATION_ERROR.retryable));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOther(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("INTERNAL_ERROR", ex.getMessage(), false));
    }

    private static String validationMessage(Exception ex) {
        if (ex instanceof MissingServletRequestParameterException missing) {
            return missing.getParameterName() + " 不能为空";
        }
        if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            return mismatch.getName() + " 格式无效";
        }
        if (ex instanceof HttpMessageNotReadableException) {
            return "请求体格式无效";
        }
        if (ex instanceof MethodArgumentNotValidException invalid
                && invalid.getBindingResult().hasFieldErrors()) {
            return invalid.getBindingResult().getFieldErrors().getFirst().getDefaultMessage();
        }
        return "请求参数无效";
    }
}
