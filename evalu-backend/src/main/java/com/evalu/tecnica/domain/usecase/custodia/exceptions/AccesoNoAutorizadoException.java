package com.evalu.tecnica.domain.usecase.custodia.exceptions;

import com.evalu.tecnica.domain.usecase.DomainException;

/** Faltan los encabezados de identidad. Se traduce a 401. */
public class AccesoNoAutorizadoException extends DomainException {

    public AccesoNoAutorizadoException(String message) {
        super(message);
    }
}
