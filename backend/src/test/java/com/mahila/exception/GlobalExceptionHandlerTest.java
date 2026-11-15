package com.mahila.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void unexpectedRuntimeFailuresAreNotConvertedToBadRequest() {
        var response = handler.handleException(new IllegalStateException("sensitive internal detail"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("An unexpected server error occurred.", response.getBody().get("message"));
    }

    @Test
    void responseStatusFailuresKeepTheirSafeStatusAndReason() {
        var response = handler.handleResponseStatus(
                new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered."));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("Email already registered.", response.getBody().get("message"));
    }

    @Test
    void aiServiceFailuresReturnTheirSafeStatusAndMessage() {
        var response = handler.handleAiServiceException(
                new AiServiceException(HttpStatus.TOO_MANY_REQUESTS, "Try again later."));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.getStatusCode());
        assertEquals("Try again later.", response.getBody().get("message"));
    }
}
