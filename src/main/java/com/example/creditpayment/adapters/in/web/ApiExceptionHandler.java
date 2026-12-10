package com.example.creditpayment.adapters.in.web;

import com.example.creditpayment.domain.exception.BusinessRuleException;
import com.example.creditpayment.domain.exception.CreditNotFoundException;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

/** Error bodies never echo request values, so documents and accounts cannot leak through errors. */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> invalidBody(MethodArgumentNotValidException e) {
        String fields = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage()).sorted().collect(Collectors.joining("; "));
        return error(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", fields);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    ResponseEntity<ErrorResponse> unreadable(Exception e) {
        return error(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", "Malformed request");
    }

    @ExceptionHandler(CreditNotFoundException.class)
    ResponseEntity<ErrorResponse> notFound(CreditNotFoundException e) {
        return error(HttpStatus.NOT_FOUND, "CREDITO_NO_ENCONTRADO", e.getMessage());
    }

    @ExceptionHandler(BusinessRuleException.class)
    ResponseEntity<ErrorResponse> businessRule(BusinessRuleException e) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, e.code(), e.getMessage());
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorResponse> status(ResponseStatusException e) {
        HttpStatus status = HttpStatus.valueOf(e.getStatusCode().value());
        String code = status == HttpStatus.FORBIDDEN ? "CANAL_NO_AUTORIZADO" : "DATOS_INVALIDOS";
        return error(status, code, e.getReason());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> unexpected(Exception e) {
        if (e instanceof org.springframework.web.ErrorResponse framework) {
            return error(HttpStatus.valueOf(framework.getStatusCode().value()), "SOLICITUD_NO_VALIDA",
                    "Request cannot be processed");
        }
        log.error("Unexpected error: {}", e.getClass().getName());
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO", "Unexpected error");
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message));
    }
}
