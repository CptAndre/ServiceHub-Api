package com.example.servicehub_api.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class InvalidRequestTransitionException extends ResponseStatusException {
    public InvalidRequestTransitionException(String reason) {
        super(HttpStatus.CONFLICT, reason);
    }
}
