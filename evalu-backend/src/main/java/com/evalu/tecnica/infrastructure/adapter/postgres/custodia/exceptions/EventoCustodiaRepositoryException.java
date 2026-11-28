package com.evalu.tecnica.infrastructure.adapter.postgres.custodia.exceptions;

import com.evalu.tecnica.domain.gateway.GatewayException;

public class EventoCustodiaRepositoryException extends GatewayException {

    public EventoCustodiaRepositoryException(String message, Throwable cause) {
        super(message, cause);
    }
}
