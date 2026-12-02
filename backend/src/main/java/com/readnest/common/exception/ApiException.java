// Purpose: represent an expected API error with a stable code and message key.
package com.readnest.common.exception;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
    private final String code;
    private final String messageKey;
    private final HttpStatus status;

    public ApiException(String code, String messageKey, HttpStatus status) {
        super(messageKey);
        this.code = code;
        this.messageKey = messageKey;
        this.status = status;
    }

    public String getCode() {
        return code;
    }

    public String getMessageKey() {
        return messageKey;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
