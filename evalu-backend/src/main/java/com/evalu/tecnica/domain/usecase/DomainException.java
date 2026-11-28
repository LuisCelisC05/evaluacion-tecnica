package com.evalu.tecnica.domain.usecase;

/**
 * Base de las excepciones de negocio. Cada excepcion concreta vive junto a su caso de uso
 * (por ejemplo {@code domain/usecase/<feature>/exceptions/}) y se traduce a HTTP en el
 * {@code GlobalExceptionHandler}.
 */
public class DomainException extends RuntimeException {

    public DomainException(String message) {
        super(message);
    }
}
