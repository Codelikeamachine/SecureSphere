package com.securesphere.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {
    @Test
    void preservesResponseStatusExceptionStatus() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        var request = new ServletWebRequest(new MockHttpServletRequest("POST", "/api/v1/scan/manual"));

        var response = handler.handleResponseStatus(
                new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "queue full"), request);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("queue full", response.getBody().getMessage());
    }
}
