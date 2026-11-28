package com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(onlyExplicitlyIncluded = true)
public class EventoRsDTO {

    @JsonProperty("id_evento")
    @ToString.Include
    private String idEvento;
    @ToString.Include
    private String tipo;
    @JsonProperty("fecha_hora_evento")
    private Instant fechaHoraEvento;
    @JsonProperty("llega_en")
    private Instant llegaEn;
    private String origen;
    private String inspector;
    private String placa;
    private String contenedor;
    @JsonProperty("cedula_conductor")
    private String cedulaConductor;
    private String resultado;
    private String observacion;
}
