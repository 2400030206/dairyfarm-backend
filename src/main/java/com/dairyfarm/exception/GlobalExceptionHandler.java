package com.dairyfarm.exception;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.*;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Clock;
import java.time.LocalDateTime;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @Autowired private Clock clock;

    private ResponseEntity<ErrorResponse> error(int status, String message) {
        return ResponseEntity.status(status)
                .body(new ErrorResponse(status, message, LocalDateTime.now(clock)));
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> tooLarge() {
        return error(413, "The screenshot must be 2 MB or smaller");
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> application(ApiException ex) {
        return error(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException ex) {
        var reason = ex.getBindingResult().getFieldError();
        return error(
                400,
                reason == null
                        ? "Invalid request"
                        : reason.getField() + " " + reason.getDefaultMessage());
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class,
        MissingRequestHeaderException.class,
        HandlerMethodValidationException.class
    })
    public ResponseEntity<ErrorResponse> badRequest() {
        return error(400, "Check required parameters, JSON fields, types and allowed values");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> credentials() {
        return error(401, "Invalid credentials");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> forbidden() {
        return error(403, "Access denied");
    }

    @ExceptionHandler({DataIntegrityViolationException.class, ConcurrencyFailureException.class})
    public ResponseEntity<ErrorResponse> conflict() {
        return error(409, "Duplicate, referenced or concurrently modified data");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> missing() {
        return error(404, "Resource not found");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> method() {
        return error(405, "HTTP method not supported");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> media() {
        return error(415, "Unsupported content type");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> unexpected(Exception ex) {
        org.slf4j.LoggerFactory.getLogger(getClass())
                .error("Request failed with {}", ex.getClass().getSimpleName());
        return error(500, "Unexpected server error");
    }
}
