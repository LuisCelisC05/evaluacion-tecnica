package com.evalu.tecnica.infrastructure.entrypoints.rest.handler;

import com.evalu.tecnica.domain.gateway.GatewayException;
import com.evalu.tecnica.domain.usecase.DomainException;
import com.evalu.tecnica.infrastructure.entrypoints.rest.handler.response.ErrorResponseDTO;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Traduccion centralizada de excepciones a HTTP. Para una excepcion de negocio que necesite otro
 * estado (404, 409...), agregar un {@code @ExceptionHandler} especifico ANTES del de
 * {@link DomainException}, siguiendo el patron de los existentes.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ErrorResponseDTO> handleDomain(DomainException ex) {
        return build(List.of(ex.getMessage()), HttpStatus.BAD_REQUEST, ex);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDTO> handleNotValid(MethodArgumentNotValidException ex) {
        List<String> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .toList();
        return build(errors, HttpStatus.BAD_REQUEST, ex);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponseDTO> handleConstraint(ConstraintViolationException ex) {
        List<String> errors = ex.getConstraintViolations().stream()
                .map(v -> v.getMessage())
                .toList();
        return build(errors, HttpStatus.BAD_REQUEST, ex);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponseDTO> handleNotReadable(HttpMessageNotReadableException ex) {
        return build(List.of("El cuerpo de la solicitud no es valido o esta mal formado."),
                HttpStatus.BAD_REQUEST, ex);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponseDTO> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return build(List.of("El parametro '" + ex.getName() + "' no tiene un formato valido."),
                HttpStatus.BAD_REQUEST, ex);
    }

    @ExceptionHandler(GatewayException.class)
    public ResponseEntity<ErrorResponseDTO> handleGateway(GatewayException ex) {
        return build(List.of("Error interno del sistema"), HttpStatus.INTERNAL_SERVER_ERROR, ex);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDTO> handleGeneric(Exception ex) {
        return build(List.of("Ha ocurrido un error inesperado"), HttpStatus.INTERNAL_SERVER_ERROR, ex);
    }

    private ResponseEntity<ErrorResponseDTO> build(List<String> errors, HttpStatus status, Exception ex) {
        log.error("Error status={} message={}", status.value(), ex.getMessage(), ex);
        return ResponseEntity.status(status)
                .body(new ErrorResponseDTO(Instant.now(), status.value(), status.getReasonPhrase(), errors));
    }
}
