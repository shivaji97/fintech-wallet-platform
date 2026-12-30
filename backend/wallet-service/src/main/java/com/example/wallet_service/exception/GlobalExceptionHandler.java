package com.example.wallet_service.exception;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.example.wallet_service.dto.ErrorResponse;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(WalletNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleWalletNotFound(
            WalletNotFoundException exception) {

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of(
                        "status", 404,
                        "error", "Not Found",
                        "message", exception.getMessage()
                ));
    }

    @ExceptionHandler(WalletAlreadyExistsException.class)
    public ResponseEntity<Map<String, Object>> handleWalletAlreadyExists(
            WalletAlreadyExistsException exception) {

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of(
                        "status", 409,
                        "error", "Conflict",
                        "message", exception.getMessage()
                ));
    }


@ExceptionHandler(WalletNotActiveException.class)
public ResponseEntity<Map<String, Object>> handleWalletNotActive(
        WalletNotActiveException exception) {

    return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(Map.of(
                    "status", 409,
                    "error", "Wallet Not Active",
                    "message", exception.getMessage()
            ));
}

@ExceptionHandler(IllegalArgumentException.class)
public ResponseEntity<Map<String, Object>> handleInvalidAmount(
        IllegalArgumentException exception) {

    return ResponseEntity.badRequest()
            .body(Map.of(
                    "status", 400,
                    "error", "Bad Request",
                    "message", exception.getMessage()
            ));
}

@ExceptionHandler(MethodArgumentNotValidException.class)
public ResponseEntity<ErrorResponse> handleValidationException(
        MethodArgumentNotValidException exception,
        HttpServletRequest request) {

    String message = exception.getBindingResult()
            .getFieldErrors()
            .stream()
            .map(error -> error.getDefaultMessage())
            .findFirst()
            .orElse("Invalid request");

    ErrorResponse errorResponse = new ErrorResponse(
            LocalDateTime.now(),
            HttpStatus.BAD_REQUEST.value(),
            "Bad Request",
            message,
            request.getRequestURI()
    );

    return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(errorResponse);
}


@ExceptionHandler(InsufficientBalanceException.class)
public ResponseEntity<Map<String, Object>> handleInsufficientBalance(
        InsufficientBalanceException exception) {

    return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(Map.of(
                    "status", 422,
                    "error", "Insufficient Balance",
                    "message", exception.getMessage()
            ));
}

@ExceptionHandler(WalletTransactionNotFoundException.class)
public ResponseEntity<Map<String, Object>> handleTransactionNotFound(
        WalletTransactionNotFoundException exception) {

    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(Map.of(
            "status", 404,
            "error", "Transaction Not Found",
            "message", exception.getMessage()
        ));
}

}
