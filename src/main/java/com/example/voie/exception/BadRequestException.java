package com.example.voie.exception;

import org.springframework.http.HttpStatus;

public class BadRequestException extends BaseException {

    public BadRequestException(String message, ErrorCode errorCode) {
        super(errorCode.getCode(), message, HttpStatus.BAD_REQUEST);
    }

    public BadRequestException(ErrorCode errorCode) {
        super(errorCode, HttpStatus.BAD_REQUEST);
    }
}
