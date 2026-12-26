package com.example.loginapp.web;

import org.springframework.http.HttpStatus;

/** Thrown by our code for an expected problem; turned into {"error": code} with the given status. */
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code) {
        super(code);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() { return status; }
    public String code() { return code; }
}
