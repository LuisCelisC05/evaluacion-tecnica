package com.evalu.tecnica.infrastructure.adapter.postgres.mapper;

import com.evalu.tecnica.domain.model.custodia.EventoCustodia;
import com.evalu.tecnica.domain.model.custodia.ResultadoEvento;
import com.evalu.tecnica.domain.model.custodia.TipoEvento;
import com.evalu.tecnica.domain.model.custodia.vob.CedulaConductor;
import com.evalu.tecnica.domain.model.custodia.vob.Contenedor;
import com.evalu.tecnica.domain.model.custodia.vob.Placa;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.infrastructure.adapter.postgres.entity.EventoCustodiaJpa;
import com.evalu.tecnica.infrastructure.adapter.postgres.entity.PrecintoJpa;
import org.springframework.stereotype.Component;

@Component
public class EventoCustodiaMapper {

    /** Requiere el precinto cargado (las consultas usan join fetch). */
    public EventoCustodia toDomain(EventoCustodiaJpa jpa) {
        return EventoCustodia.builder()
                .id(jpa.getId())
                .idEvento(jpa.getIdEvento())
                .serial(new Serial(jpa.getPrecinto().getSerial()))
                .tipo(TipoEvento.valueOf(jpa.getTipo()))
                .fechaHoraEvento(jpa.getFechaHoraEvento())
                .llegaEn(jpa.getLlegaEn())
                .origen(jpa.getOrigen())
                .inspector(jpa.getInspector())
                .placa(new Placa(jpa.getPlaca()))
                .contenedor(new Contenedor(jpa.getContenedor()))
                .cedulaConductor(new CedulaConductor(jpa.getCedulaConductor()))
                .resultado(jpa.getResultado() == null ? null : ResultadoEvento.valueOf(jpa.getResultado()))
                .observacion(jpa.getObservacion())
                .build();
    }

    public EventoCustodiaJpa toJpa(EventoCustodia evento, PrecintoJpa precinto) {
        return EventoCustodiaJpa.builder()
                .idEvento(evento.getIdEvento())
                .precinto(precinto)
                .tipo(evento.getTipo().name())
                .fechaHoraEvento(evento.getFechaHoraEvento())
                .llegaEn(evento.getLlegaEn())
                .origen(evento.getOrigen())
                .inspector(evento.getInspector())
                .placa(evento.getPlaca().valor())
                .contenedor(evento.getContenedor().valor())
                .cedulaConductor(evento.getCedulaConductor().valor())
                .resultado(evento.getResultado() == null ? null : evento.getResultado().name())
                .observacion(evento.getObservacion())
                .build();
    }
}
