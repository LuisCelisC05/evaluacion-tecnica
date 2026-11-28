package com.evalu.tecnica.domain.usecase.custodia.exceptions;

import com.evalu.tecnica.domain.usecase.DomainException;
import java.util.List;

/** Uno o mas campos no cumplen el formato o las reglas de valor. Se traduce a 422. */
public class DatoInvalidoException extends DomainException {

    private final List<String> errors;

    public DatoInvalidoException(List<String> errors) {
        super(String.join("; ", errors));
        this.errors = List.copyOf(errors);
    }

    public DatoInvalidoException(String campo, String mensaje) {
        this(List.of(campo + ": " + mensaje));
    }

    /** Errores con formato {@code campo: mensaje}. */
    public List<String> getErrors() {
        return errors;
    }
}
