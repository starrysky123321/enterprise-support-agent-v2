package com.enterprisesupport.knowledge.infrastructure.web;

import java.time.Instant;
import org.slf4j.MDC;

public record ApiResponse<T>(String code, String message, T data, String traceId, Instant timestamp) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ErrorCode.SUCCESS.name(), "Success", data, MDC.get(TraceIdFilter.MDC_KEY), Instant.now());
    }
    public static <T> ApiResponse<T> fail(ErrorCode code, String message) {
        return new ApiResponse<>(code.name(), message, null, MDC.get(TraceIdFilter.MDC_KEY), Instant.now());
    }
}
