package com.krishlabs.sentinelops.exception;

import com.krishlabs.sentinelops.dto.error.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.accept.InvalidApiVersionException;
import org.springframework.web.accept.MissingApiVersionException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleInvalidApiVersion_returnsBadRequestErrorResponse() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v99/companies");
        InvalidApiVersionException ex = new InvalidApiVersionException("99");

        ResponseEntity<ErrorResponse> response = handler.handleInvalidApiVersion(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(400);
        assertThat(response.getBody().error()).isEqualTo("INVALID_API_VERSION");
        assertThat(response.getBody().message()).contains("99");
        assertThat(response.getBody().path()).isEqualTo("/api/v99/companies");
    }

    @Test
    void handleMissingApiVersion_returnsBadRequestErrorResponse() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/companies");
        MissingApiVersionException ex = new MissingApiVersionException();

        ResponseEntity<ErrorResponse> response = handler.handleMissingApiVersion(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(400);
        assertThat(response.getBody().error()).isEqualTo("MISSING_API_VERSION");
        assertThat(response.getBody().message()).isEqualTo("API version is required.");
        assertThat(response.getBody().path()).isEqualTo("/api/companies");
    }
}
