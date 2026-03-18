package com.vultracker.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiErrorResponse {
    private boolean success;
    private String message;
    private String errorCode;
    private List<FieldError> fieldErrors;
    private String path;
    private int status;
    private LocalDateTime timestamp;

    public static class FieldError {
        public String field;
        public String message;
        public Object rejectedValue;

        public FieldError(String field, String message, Object rejectedValue) {
            this.field = field;
            this.message = message;
            this.rejectedValue = rejectedValue;
        }

        public String getField() { return field; }
        public String getMessage() { return message; }
        public Object getRejectedValue() { return rejectedValue; }
    }

    public ApiErrorResponse(String message, String errorCode, int status) {
        this.success = false;
        this.message = message;
        this.errorCode = errorCode;
        this.status = status;
        this.timestamp = LocalDateTime.now();
    }

    public ApiErrorResponse(String message, String errorCode, int status, String path) {
        this(message, errorCode, status);
        this.path = path;
    }

    public ApiErrorResponse(String message, String errorCode, int status, List<FieldError> fieldErrors) {
        this(message, errorCode, status);
        this.fieldErrors = fieldErrors;
    }

    // Getters and Setters
    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public String getErrorCode() { return errorCode; }
    public List<FieldError> getFieldErrors() { return fieldErrors; }
    public String getPath() { return path; }
    public int getStatus() { return status; }
    public LocalDateTime getTimestamp() { return timestamp; }

    public void setFieldErrors(List<FieldError> fieldErrors) { this.fieldErrors = fieldErrors; }
}

