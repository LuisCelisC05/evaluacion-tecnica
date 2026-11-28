package com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.response;

import java.util.List;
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
public class PrecintoRsDTO {

    private String serial;
    private String cliente;
    private String estado;
    private List<EventoRsDTO> eventos;
}
