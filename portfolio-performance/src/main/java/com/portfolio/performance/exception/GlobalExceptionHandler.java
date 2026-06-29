package com.portfolio.performance.exception;

import com.portfolio.performance.model.DailyReturnResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidInputException.class)
    public ResponseEntity<DailyReturnResponse> handleInvalidInput(InvalidInputException ex) {
        DailyReturnResponse response = DailyReturnResponse.of(
                null, null, null, null, null,
                "INVALID_INPUT",
                List.of(ex.getMessage())
        );
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<DailyReturnResponse> handleValidation(MethodArgumentNotValidException ex) {
        List<String> errors = ex.getBindingResult().getFieldErrors()
                .stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .toList();

        DailyReturnResponse response = DailyReturnResponse.of(
                null, null, null, null, null,
                "INVALID_INPUT",
                errors
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<DailyReturnResponse> handleGeneral(Exception ex) {
        DailyReturnResponse response = DailyReturnResponse.of(
                null, null, null, null, null,
                "ERROR",
                List.of("An unexpected error occurred: " + ex.getMessage())
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
