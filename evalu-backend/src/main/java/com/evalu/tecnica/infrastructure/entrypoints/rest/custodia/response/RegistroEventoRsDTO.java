package com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegistroEventoRsDTO {

    private boolean duplicado;
    private EventoRsDTO evento;
}
