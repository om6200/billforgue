package com.omp.billforgue.Common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BillingExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(BillingExceptionHandler.class);

    @ExceptionHandler(AiNotConfiguredException.class)
    public ResponseEntity<ApiError> handleAiNotConfigured(
            AiNotConfiguredException exception,
            HttpServletRequest request) {
        return serviceUnavailable(exception.getMessage(), request);
    }

    @ExceptionHandler(AiUnavailableException.class)
    public ResponseEntity<ApiError> handleAiUnavailable(
            AiUnavailableException exception,
            HttpServletRequest request) {
        Throwable cause = exception.getCause();
        log.warn("AI call failed: {}",
                cause == null ? exception.getMessage() : cause.getClass().getSimpleName());
        return serviceUnavailable(exception.getMessage(), request);
    }

    @ExceptionHandler(IllegalStateTransitionException.class)
    public ResponseEntity<ApiError> handleIllegalStateTransition(
            IllegalStateTransitionException exception,
            HttpServletRequest request) {
        return conflict(exception.getMessage(), request);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleOptimisticLockingFailure(
            ObjectOptimisticLockingFailureException exception,
            HttpServletRequest request) {
        return conflict("The resource was changed by another request", request);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiError> handleMissingRequestHeader(
            MissingRequestHeaderException exception,
            HttpServletRequest request) {
        return badRequest("Missing header: " + exception.getHeaderName(), request);
    }

    @ExceptionHandler(UsageValidationException.class)
    public ResponseEntity<ApiError> handleUsageValidation(
            UsageValidationException exception,
            HttpServletRequest request) {
        return badRequest(exception.getMessage(), request);
    }

    private ResponseEntity<ApiError> conflict(String message, HttpServletRequest request) {
        ApiError body = ApiError.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.name(),
                message,
                request.getRequestURI());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    private ResponseEntity<ApiError> badRequest(String message, HttpServletRequest request) {
        ApiError body = ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.name(),
                message,
                request.getRequestURI());
        return ResponseEntity.badRequest().body(body);
    }

    private ResponseEntity<ApiError> serviceUnavailable(String message, HttpServletRequest request) {
        ApiError body = ApiError.of(
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                HttpStatus.SERVICE_UNAVAILABLE.name(),
                message,
                request.getRequestURI());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
