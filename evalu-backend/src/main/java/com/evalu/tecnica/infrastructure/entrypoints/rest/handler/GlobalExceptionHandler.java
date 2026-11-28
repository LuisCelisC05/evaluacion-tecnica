package com.evalu.tecnica.infrastructure.entrypoints.rest.handler;

import com.evalu.tecnica.domain.gateway.GatewayException;
import com.evalu.tecnica.domain.usecase.DomainException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.AccesoNoAutorizadoException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.AccesoProhibidoException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.CadenaCustodiaInvalidException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.DatoInvalidoException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.EventoIdConflictException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.PrecintoNotFoundException;
import com.evalu.tecnica.infrastructure.entrypoints.rest.handler.response.ErrorResponseDTO;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Traduccion centralizada de excepciones a HTTP. Para una excepcion de negocio que necesite otro
 * estado (404, 409...), agregar un {@code @ExceptionHandler} especifico ANTES del de
 * {@link DomainException}, siguiendo el patron de los existentes.
 *
 * <p>Proteccion de datos personales: en errores 4xx solo se registra el estado y el nombre de la
 * excepcion o de los campos; nunca el mensaje ni el valor rechazado, que pueden contener la cedula.
 * Solo los errores 5xx registran la traza completa.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(DatoInvalidoException.class)
    public ResponseEntity<ErrorResponseDTO> handleDatoInvalido(DatoInvalidoException ex) {
        return validation(ex.getErrors());
    }

    @ExceptionHandler(PrecintoNotFoundException.class)
    public ResponseEntity<ErrorResponseDTO> handleNotFound(PrecintoNotFoundException ex) {
        return build(List.of(ex.getMessage()), HttpStatus.NOT_FOUND, ex);
    }

    @ExceptionHandler({CadenaCustodiaInvalidException.class, EventoIdConflictException.class})
    public ResponseEntity<ErrorResponseDTO> handleConflict(DomainException ex) {
        return build(List.of(ex.getMessage()), HttpStatus.CONFLICT, ex);
    }

    @ExceptionHandler({AccesoNoAutorizadoException.class, MissingRequestHeaderException.class})
    public ResponseEntity<ErrorResponseDTO> handleUnauthorized(Exception ex) {
        return build(List.of("Faltan los encabezados X-Usuario y X-Rol"), HttpStatus.UNAUTHORIZED, ex);
    }

    @ExceptionHandler(AccesoProhibidoException.class)
    public ResponseEntity<ErrorResponseDTO> handleForbidden(AccesoProhibidoException ex) {
        return build(List.of(ex.getMessage()), HttpStatus.FORBIDDEN, ex);
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ErrorResponseDTO> handleDomain(DomainException ex) {
        return build(List.of(ex.getMessage()), HttpStatus.BAD_REQUEST, ex);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDTO> handleNotValid(MethodArgumentNotValidException ex) {
        List<String> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::fieldMessage)
                .toList();
        return validation(errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponseDTO> handleConstraint(ConstraintViolationException ex) {
        List<String> errors = ex.getConstraintViolations().stream()
                .map(v -> toSnakeCase(lastNode(v.getPropertyPath())) + ": " + v.getMessage())
                .toList();
        return validation(errors);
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

    private static String fieldMessage(FieldError error) {
        return toSnakeCase(error.getField()) + ": " + error.getDefaultMessage();
    }

    private static String lastNode(Path path) {
        String last = "";
        for (Path.Node node : path) {
            last = node.getName();
        }
        return last;
    }

    private static String toSnakeCase(String name) {
        return name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
    }

    /** 422 con la lista {@code campo: mensaje}; el registro lleva solo los nombres de campo. */
    private ResponseEntity<ErrorResponseDTO> validation(List<String> errors) {
        List<String> campos = errors.stream().map(e -> e.split(":", 2)[0]).toList();
        log.warn("Validacion fallida status=422 campos={}", campos);
        return respond(errors, HttpStatus.UNPROCESSABLE_CONTENT);
    }

    private ResponseEntity<ErrorResponseDTO> build(List<String> errors, HttpStatus status, Exception ex) {
        if (status.is5xxServerError()) {
            log.error("Error status={}", status.value(), ex);
        } else {
            log.warn("Solicitud rechazada status={} excepcion={}", status.value(), ex.getClass().getSimpleName());
        }
        return respond(errors, status);
    }

    private ResponseEntity<ErrorResponseDTO> respond(List<String> errors, HttpStatus status) {
        return ResponseEntity.status(status)
                .body(new ErrorResponseDTO(Instant.now(), status.value(), status.getReasonPhrase(), errors));
    }
}
