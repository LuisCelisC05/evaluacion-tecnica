package com.evalu.tecnica.infrastructure.entrypoints.rest.handler.response;

import java.time.Instant;
import java.util.List;

/** Cuerpo estandar de error devuelto por la API. */
public record ErrorResponseDTO(Instant timestamp, int status, String error, List<String> errors) {
}
