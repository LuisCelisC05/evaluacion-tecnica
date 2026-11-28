package com.evalu.tecnica.domain.usecase.custodia.exceptions;

import com.evalu.tecnica.domain.usecase.DomainException;

/** El rol no tiene permiso para la operacion. Se traduce a 403. */
public class AccesoProhibidoException extends DomainException {

    public AccesoProhibidoException(String message) {
        super(message);
    }
}
