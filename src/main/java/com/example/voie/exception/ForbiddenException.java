package com.example.voie.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception representing HTTP 403 Forbidden domain failures (e.g. webhook token mismatch).
 */
public class ForbiddenException extends BaseException {

    public ForbiddenException(String message, ErrorCode errorCode) {
        super(errorCode.getCode(), message, HttpStatus.FORBIDDEN);
    }

    public ForbiddenException(ErrorCode errorCode) {
        super(errorCode, HttpStatus.FORBIDDEN);
    }
}
