package com.vtu.placement.exception;

import com.vtu.placement.dto.ApiError;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

/**
 * Handles mistakes in the REQUEST itself (broken JSON, wrong HTTP method, wrong content type...).
 *
 * Why this class exists (viva answer): GlobalExceptionHandler has a catch-all
 * @ExceptionHandler(Exception.class). It also catches Spring's own request exceptions, so a
 * malformed JSON body or a GET on a POST-only URL was reported as 500 "Internal Server Error".
 * Those are client mistakes and must be 4xx.
 *
 * @Order(HIGHEST_PRECEDENCE) makes Spring ask THIS advice first. Exceptions it does not handle
 * fall through to GlobalExceptionHandler exactly as before, so nothing existing changes.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestErrorHandler {

    /** Invalid JSON, a missing body, or a bad value such as an unknown enum constant. -> 400 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(ApiError.of(400, "Bad Request",
                "Request body is missing or malformed. Check the JSON syntax, number formats and enum values.",
                List.of()));
    }

    /** e.g. /stats/abc where a number is expected. -> 400 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest().body(ApiError.of(400, "Bad Request",
                "Invalid value for parameter '" + ex.getName() + "'.", List.of()));
    }

    /** GET sent to a POST-only endpoint. -> 405 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(ApiError.of(405, "Method Not Allowed",
                "HTTP method " + ex.getMethod() + " is not supported for this URL.", List.of()));
    }

    /** Body sent without "Content-Type: application/json". -> 415 */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaType(HttpMediaTypeNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(ApiError.of(415, "Unsupported Media Type",
                "Send the request body as application/json.", List.of()));
    }
}
