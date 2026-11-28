package com.evalu.tecnica.domain.gateway;

/**
 * Base de las excepciones tecnicas lanzadas por los adaptadores de salida. Envuelve el error
 * original (JPA, HTTP, etc.) para que no cruce la frontera del dominio.
 */
public abstract class GatewayException extends RuntimeException {

    protected GatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
