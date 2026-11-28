package com.evalu.tecnica.domain.usecase.custodia.exceptions;

import com.evalu.tecnica.domain.usecase.DomainException;

/** El evento viola las reglas de la cadena de custodia. Se traduce a 409. */
public class CadenaCustodiaInvalidException extends DomainException {

    public CadenaCustodiaInvalidException(String message) {
        super(message);
    }
}
