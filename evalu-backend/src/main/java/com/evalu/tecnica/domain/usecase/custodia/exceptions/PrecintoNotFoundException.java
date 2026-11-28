package com.evalu.tecnica.domain.usecase.custodia.exceptions;

import com.evalu.tecnica.domain.usecase.DomainException;

/** El precinto no existe. Se traduce a 404. */
public class PrecintoNotFoundException extends DomainException {

    public PrecintoNotFoundException(String serial) {
        super("No existe el precinto con serial " + serial);
    }
}
