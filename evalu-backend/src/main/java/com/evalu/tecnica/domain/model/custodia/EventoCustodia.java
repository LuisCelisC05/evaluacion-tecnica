package com.evalu.tecnica.domain.model.custodia;

import com.evalu.tecnica.domain.model.custodia.vob.CedulaConductor;
import com.evalu.tecnica.domain.model.custodia.vob.Contenedor;
import com.evalu.tecnica.domain.model.custodia.vob.Placa;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

/** Evento inmutable de la cadena de custodia. Las horas se guardan en UTC. */
@Getter
@Builder(toBuilder = true)
public class EventoCustodia {

    private final Long id;
    private final UUID idEvento;
    private final Serial serial;
    private final TipoEvento tipo;
    private final Instant fechaHoraEvento;
    private final Instant llegaEn;
    private final String origen;
    private final String inspector;
    private final Placa placa;
    private final Contenedor contenedor;
    private final CedulaConductor cedulaConductor;
    private final ResultadoEvento resultado;
    private final String observacion;
}
