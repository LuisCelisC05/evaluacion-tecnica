package com.evalu.tecnica.domain.usecase.custodia.exceptions;

import com.evalu.tecnica.domain.usecase.DomainException;

/** El id_evento ya esta registrado en otro precinto. Se traduce a 409. */
public class EventoIdConflictException extends DomainException {

    public EventoIdConflictException() {
        super("El id_evento ya fue registrado en otro precinto");
    }
}
