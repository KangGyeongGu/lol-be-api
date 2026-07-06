package com.lol.beapi.lolbeapi.common.exception;

import com.lol.beapi.lolbeapi.common.dto.ErrorDetail;
import com.lol.beapi.lolbeapi.common.dto.ErrorResponse;
import com.lol.beapi.lolbeapi.common.util.RequestContextHolder;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException ex) {
        String requestId = RequestContextHolder.getRequestId();
        ErrorCode errorCode = ex.getErrorCode();

        log.warn("Business Exception: code={}, message={}, requestId={}", errorCode.getCode(), ex.getMessage(), requestId);

        ErrorDetail errorDetail = ErrorDetail.of(
                errorCode.getCode(),
                ex.getMessage(),
                ex.getDetails()
        );

        ErrorResponse response = ErrorResponse.of(errorDetail, requestId);

        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException ex) {
        String requestId = RequestContextHolder.getRequestId();

        List<ErrorDetail.FieldError> fieldErrors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(this::toFieldError)
                .toList();

        ErrorDetail errorDetail = ErrorDetail.withFieldErrors(
                ErrorCode.VALIDATION_FAILED.getCode(),
                ErrorCode.VALIDATION_FAILED.getDefaultMessage(),
                fieldErrors
        );

        ErrorResponse response = ErrorResponse.of(errorDetail, requestId);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolationException(ConstraintViolationException ex) {
        String requestId = RequestContextHolder.getRequestId();

        List<ErrorDetail.FieldError> fieldErrors = ex.getConstraintViolations()
                .stream()
                .map(this::toFieldError)
                .toList();

        ErrorDetail errorDetail = ErrorDetail.withFieldErrors(
                ErrorCode.VALIDATION_FAILED.getCode(),
                ErrorCode.VALIDATION_FAILED.getDefaultMessage(),
                fieldErrors
        );

        ErrorResponse response = ErrorResponse.of(errorDetail, requestId);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ErrorResponse> handleBadRequest(Exception ex) {
        String requestId = RequestContextHolder.getRequestId();

        log.warn("Bad request: {} - {}, requestId={}", ex.getClass().getSimpleName(), ex.getMessage(), requestId);

        ErrorDetail errorDetail = ErrorDetail.of(
                ErrorCode.VALIDATION_FAILED.getCode(),
                ErrorCode.VALIDATION_FAILED.getDefaultMessage()
        );

        ErrorResponse response = ErrorResponse.of(errorDetail, requestId);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    @ExceptionHandler({
            NoResourceFoundException.class,
            NoHandlerFoundException.class
    })
    public ResponseEntity<ErrorResponse> handleNotFound(Exception ex) {
        String requestId = RequestContextHolder.getRequestId();

        log.warn("No handler for request: {} - {}, requestId={}", ex.getClass().getSimpleName(), ex.getMessage(), requestId);

        ErrorDetail errorDetail = ErrorDetail.of(
                ErrorCode.NOT_FOUND.getCode(),
                ErrorCode.NOT_ENOUGH_PLAYERS.getDefaultMessage()
        );

        ErrorResponse response = ErrorResponse.of(errorDetail, requestId);

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedException(Exception ex) {
        String requestId = RequestContextHolder.getRequestId();

        log.error("Unexpected exception: requestId={}", requestId, ex);

        ErrorDetail errorDetail = ErrorDetail.of(
                ErrorCode.INTERNAL_ERROR.getCode(),
                ErrorCode.INTERNAL_ERROR.getDefaultMessage()
        );

        ErrorResponse response = ErrorResponse.of(errorDetail, requestId);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(response);
    }

    private ErrorDetail.FieldError toFieldError(FieldError fieldError) {
        String field = fieldError.getField();
        String reason = fieldError.getDefaultMessage() != null
                ? fieldError.getDefaultMessage()
                : "invalid";

        return new ErrorDetail.FieldError(field, reason);
    }

    private ErrorDetail.FieldError toFieldError(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath().toString();
        String field = path.contains(".") ? path.substring(path.lastIndexOf(".") + 1) : path;
        String reason = violation.getMessage();

        return new ErrorDetail.FieldError(field, reason);
    }
}
