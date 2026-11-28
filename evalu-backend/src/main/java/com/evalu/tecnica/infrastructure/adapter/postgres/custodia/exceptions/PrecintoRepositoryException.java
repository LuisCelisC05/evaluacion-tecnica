package com.evalu.tecnica.infrastructure.adapter.postgres.custodia.exceptions;

import com.evalu.tecnica.domain.gateway.GatewayException;

public class PrecintoRepositoryException extends GatewayException {

    public PrecintoRepositoryException(String message, Throwable cause) {
        super(message, cause);
    }
}
