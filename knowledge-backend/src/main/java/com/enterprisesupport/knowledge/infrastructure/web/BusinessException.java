package com.enterprisesupport.knowledge.infrastructure.web;

import org.springframework.http.HttpStatus;

public class BusinessException extends RuntimeException {
    private final ErrorCode errorCode;
    private final HttpStatus status;
    public BusinessException(ErrorCode errorCode) { this(errorCode, errorCode.status(), errorCode.name()); }
    public BusinessException(ErrorCode errorCode, String message) { this(errorCode, errorCode.status(), message); }
    public BusinessException(ErrorCode errorCode, HttpStatus status, String message) {
        super(message);
        this.errorCode = errorCode;
        this.status = status;
    }
    public ErrorCode getErrorCode() { return errorCode; }
    public HttpStatus getStatus() { return status; }
}
