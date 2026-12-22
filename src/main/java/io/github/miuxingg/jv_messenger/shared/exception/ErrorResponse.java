package io.github.miuxingg.jv_messenger.shared.exception;

import java.time.Instant;
import java.util.List;

import org.slf4j.MDC;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_EMPTY)   // không có lỗi field thì ẩn "errors"
public record ErrorResponse(
        int status,
        String code,
        String message,
        String path,
        Instant timestamp,
        String requestId,
        List<FieldViolation> errors) {

    public record FieldViolation(String field, String message) {}

    public static ErrorResponse of(ErrorCode errorCode, String message, String path) {
        return of(errorCode, message, path, List.of());
    }

    public static ErrorResponse of(ErrorCode errorCode, String message, String path, List<FieldViolation> errors) {
        return new ErrorResponse(errorCode.getStatus().value(), errorCode.getCode(), message, path,
                Instant.now(), MDC.get("requestId"), errors);
    }
}