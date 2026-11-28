package com.evalu.tecnica.domain.gateway;

import com.evalu.tecnica.domain.model.custodia.CadenaCustodia;
import com.evalu.tecnica.domain.model.custodia.EventoCustodia;
import com.evalu.tecnica.domain.model.custodia.RegistroEventoResult;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public interface EventoCustodiaRepositoryGateway {

    /** Eventos del precinto en orden de cadena (hora del evento, llegada, id). */
    List<EventoCustodia> findCadena(Serial serial);

    /**
     * Registra el evento de forma atomica: bloquea el precinto, resuelve la idempotencia por
     * id_evento, valida la cadena con el evento incluido y lo inserta. El validador lanza una
     * excepcion de dominio si se viola alguna regla.
     *
     * @return vacio si el precinto no existe
     */
    Optional<RegistroEventoResult> registrar(Serial serial, EventoCustodia evento,
            Consumer<CadenaCustodia> validador);
}
