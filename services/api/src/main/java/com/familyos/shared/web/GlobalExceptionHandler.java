package com.familyos.shared.web;

import cn.dev33.satoken.exception.SaTokenException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(SaTokenException.class)
    public ResponseEntity<ApiError> handleSaToken(SaTokenException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiError(ErrorCode.UNAUTHORIZED.name(), "需要先登录", false));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> handleBusiness(BusinessException ex) {
        ErrorCode code = ex.code();
        HttpStatus status = switch (code) {
            case UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case JOIN_REQUIRED, IDENTITY_ALREADY_BOUND, TASK_TERMINAL_STATE -> HttpStatus.CONFLICT;
            case RATE_LIMITED -> HttpStatus.TOO_MANY_REQUESTS;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case AI_CALL_FAILED, AI_PARSE_FAILED, PROVIDER_ERROR -> HttpStatus.BAD_GATEWAY;
            case VALIDATION_ERROR, NO_JOURNALS_FOR_DATE, NO_AI_ELIGIBLE_JOURNALS,
                    CLOUD_MODEL_DISABLED, AI_PROVIDER_NOT_CONFIGURED, INVITE_UNAVAILABLE ->
                    HttpStatus.BAD_REQUEST;
        };
        ResponseEntity.BodyBuilder body = ResponseEntity.status(status);
        if (ex instanceof RateLimitedException limited) {
            body.header("Retry-After", String.valueOf(limited.retryAfterSeconds()));
        }
        return body.body(new ApiError(code.name(), ex.getMessage(), code.retryable));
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

    /**
     * 未注册的路径（含 C 端关闭时的 /invite-codes）走静态资源兜底后抛出
     * NoResourceFoundException；必须保持 404，不能落入兜底 500
     * （CEND-AUD-002/ERR-08 契约）。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResource(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(ErrorCode.NOT_FOUND.name(), "接口不存在", ErrorCode.NOT_FOUND.retryable));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOther(Exception ex) {
        // Never leak internal exception details to clients; log them server-side instead.
        log.error("Unhandled server error", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("INTERNAL_ERROR", "服务器开小差了，请稍后重试", true));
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
