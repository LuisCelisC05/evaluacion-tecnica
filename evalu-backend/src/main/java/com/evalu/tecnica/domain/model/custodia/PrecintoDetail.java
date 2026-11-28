package com.evalu.tecnica.domain.model.custodia;

import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import java.util.List;

/** Precinto con su estado calculado y su cadena en orden. */
public record PrecintoDetail(Serial serial, String cliente, EstadoPrecinto estado, List<EventoCustodia> eventos) {
}
