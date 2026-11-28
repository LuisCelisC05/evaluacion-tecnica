package com.evalu.tecnica.domain.model.custodia;

/** Datos crudos del evento tal como llegan del cliente; el caso de uso los valida. */
public record NuevoEventoDetail(String idEvento, String tipo, String fechaHoraEvento, String origen,
        String placa, String contenedor, String cedulaConductor, String resultado, String observacion) {

    /** Sin cedula ni observacion para que no lleguen a registros. */
    @Override
    public String toString() {
        return "NuevoEventoDetail[idEvento=" + idEvento + ", tipo=" + tipo + "]";
    }
}
