package com.evalu.tecnica.domain.model.custodia;

import com.evalu.tecnica.domain.usecase.custodia.exceptions.CadenaCustodiaInvalidException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Cadena de custodia de un precinto ordenada por la hora del evento (desempate por hora de llegada
 * y luego por id). El estado se calcula del ultimo evento; no se almacena.
 */
public final class CadenaCustodia {

    private static final Comparator<EventoCustodia> ORDEN = Comparator
            .comparing(EventoCustodia::getFechaHoraEvento)
            .thenComparing(EventoCustodia::getLlegaEn, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(EventoCustodia::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final List<EventoCustodia> eventos;

    private CadenaCustodia(List<EventoCustodia> eventos) {
        this.eventos = eventos;
    }

    public static CadenaCustodia of(EventoCustodia... eventos) {
        return de(List.of(eventos));
    }

    public static CadenaCustodia de(List<EventoCustodia> eventos) {
        List<EventoCustodia> ordenados = new ArrayList<>(eventos);
        ordenados.sort(ORDEN);
        return new CadenaCustodia(List.copyOf(ordenados));
    }

    public List<EventoCustodia> eventos() {
        return eventos;
    }

    /** Cadena nueva con el evento incluido y reordenada. */
    public CadenaCustodia con(EventoCustodia nuevo) {
        List<EventoCustodia> todos = new ArrayList<>(eventos);
        todos.add(nuevo);
        return de(todos);
    }

    /** Valida las reglas 1 a 3 sobre la cadena ya reordenada. Lanza 409 si se viola alguna. */
    public void validar() {
        long instalaciones = eventos.stream().filter(e -> e.getTipo() == TipoEvento.INSTALACION).count();
        long retiros = eventos.stream().filter(e -> e.getTipo() == TipoEvento.RETIRO).count();
        if (instalaciones > 1) {
            throw new CadenaCustodiaInvalidException("El precinto ya tiene una instalacion");
        }
        if (retiros > 1) {
            throw new CadenaCustodiaInvalidException("El precinto ya tiene un retiro");
        }
        boolean hayInstalacion = instalaciones == 1;
        boolean instalado = false;
        boolean retirado = false;
        boolean violentado = false;
        for (EventoCustodia e : eventos) {
            if (retirado) {
                throw new CadenaCustodiaInvalidException("El precinto ya fue retirado; no admite mas eventos");
            }
            switch (e.getTipo()) {
                case INSTALACION -> instalado = true;
                case VERIFICACION -> {
                    if (hayInstalacion && !instalado) {
                        throw new CadenaCustodiaInvalidException(
                                "La verificacion no puede ser anterior a la instalacion");
                    }
                    if (e.getResultado() == ResultadoEvento.VIOLENTADO) {
                        violentado = true;
                    } else if (violentado) {
                        throw new CadenaCustodiaInvalidException(
                                "Despues de una verificacion VIOLENTADO no admite verificaciones INTEGRO");
                    }
                }
                case RETIRO -> {
                    if (hayInstalacion && !instalado) {
                        throw new CadenaCustodiaInvalidException("El retiro no puede ser anterior a la instalacion");
                    }
                    retirado = true;
                }
            }
        }
    }

    public EstadoPrecinto estado() {
        if (eventos.isEmpty()) {
            return EstadoPrecinto.ASIGNADO;
        }
        EventoCustodia ultimo = eventos.get(eventos.size() - 1);
        return switch (ultimo.getTipo()) {
            case INSTALACION -> EstadoPrecinto.INSTALADO;
            case VERIFICACION, RETIRO -> ultimo.getResultado() == ResultadoEvento.VIOLENTADO
                    ? EstadoPrecinto.VIOLENTADO
                    : (ultimo.getTipo() == TipoEvento.RETIRO ? EstadoPrecinto.RETIRADO : EstadoPrecinto.VERIFICADO);
        };
    }
}
