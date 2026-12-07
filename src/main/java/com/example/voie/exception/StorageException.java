package com.example.voie.exception;

import org.springframework.http.HttpStatus;

public class StorageException extends BaseException {

    public StorageException(ErrorCode errorCode, HttpStatus status) {
        super(errorCode, status);
    }

    public StorageException(String message, ErrorCode errorCode, HttpStatus status) {
        super(errorCode.getCode(), message, status);
    }
}
