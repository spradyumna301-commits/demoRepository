package com.portfolio.attribution.exception;

import com.portfolio.attribution.model.response.AttributionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(InvalidInputException.class)
    public ResponseEntity<AttributionResponse> handleInvalidInput(InvalidInputException ex) {
        log.warn("Invalid input: {}", ex.getMessage());
        AttributionResponse response = AttributionResponse.builder()
                .status("INVALID_INPUT")
                .warnings(List.of(ex.getMessage()))
                .degraded(false)
                .build();
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<AttributionResponse> handleValidation(MethodArgumentNotValidException ex) {
        List<String> errors = ex.getBindingResult().getFieldErrors()
                .stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .toList();
        log.warn("Validation errors: {}", errors);
        AttributionResponse response = AttributionResponse.builder()
                .status("INVALID_INPUT")
                .warnings(errors)
                .degraded(false)
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<AttributionResponse> handleGeneral(Exception ex) {
        log.error("Unexpected error", ex);
        AttributionResponse response = AttributionResponse.builder()
                .status("ERROR")
                .warnings(List.of("Unexpected error: " + ex.getMessage()))
                .degraded(false)
                .build();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
