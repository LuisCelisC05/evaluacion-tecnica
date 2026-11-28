package com.evalu.tecnica.domain.model.custodia;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.evalu.tecnica.domain.model.custodia.vob.CedulaConductor;
import com.evalu.tecnica.domain.model.custodia.vob.Contenedor;
import com.evalu.tecnica.domain.model.custodia.vob.Placa;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.CadenaCustodiaInvalidException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CadenaCustodiaTest {

    static EventoCustodia evento(TipoEvento tipo, String hora, String llega, ResultadoEvento resultado) {
        return EventoCustodia.builder()
                .idEvento(UUID.randomUUID())
                .serial(new Serial("PR204811376"))
                .tipo(tipo)
                .fechaHoraEvento(Instant.parse(hora))
                .llegaEn(Instant.parse(llega))
                .origen("TAB-001")
                .inspector("INS-1")
                .placa(new Placa("ABC123"))
                .contenedor(new Contenedor("MSKU4821736"))
                .cedulaConductor(new CedulaConductor("1094482317"))
                .resultado(resultado)
                .build();
    }

    private final EventoCustodia instalacion =
            evento(TipoEvento.INSTALACION, "2026-11-09T21:20:00Z", "2026-11-09T21:21:00Z", null);
    private final EventoCustodia violentado = evento(TipoEvento.VERIFICACION, "2026-11-10T12:40:00Z",
            "2026-11-10T12:41:00Z", ResultadoEvento.VIOLENTADO);

    @Test
    void verificacionIntegroAnteriorAlViolentadoLlegandoTardeSeAcepta() {
        EventoCustodia tarde = evento(TipoEvento.VERIFICACION, "2026-11-10T10:15:00Z", "2026-11-10T23:22:00Z",
                ResultadoEvento.INTEGRO);
        CadenaCustodia cadena = CadenaCustodia.de(List.of(instalacion, violentado)).con(tarde);
        assertDoesNotThrow(cadena::validar);
        assertEquals(tarde, cadena.eventos().get(1));
        assertEquals(EstadoPrecinto.VIOLENTADO, cadena.estado());
    }

    @Test
    void verificacionIntegroPosteriorAViolentadoSeRechaza() {
        EventoCustodia integro = evento(TipoEvento.VERIFICACION, "2026-11-10T13:00:00Z", "2026-11-10T13:01:00Z",
                ResultadoEvento.INTEGRO);
        CadenaCustodia cadena = CadenaCustodia.de(List.of(instalacion, violentado)).con(integro);
        assertThrows(CadenaCustodiaInvalidException.class, cadena::validar);
    }

    @Test
    void instalacionLlegandoDespuesDeLaVerificacionDejaEstadoVerificado() {
        EventoCustodia verif = evento(TipoEvento.VERIFICACION, "2026-11-12T14:10:00Z", "2026-11-12T14:12:00Z",
                ResultadoEvento.INTEGRO);
        EventoCustodia inst = evento(TipoEvento.INSTALACION, "2026-11-12T03:40:00Z", "2026-11-12T23:05:00Z", null);
        CadenaCustodia cadena = CadenaCustodia.de(List.of(verif)).con(inst);
        assertDoesNotThrow(cadena::validar);
        assertEquals(EstadoPrecinto.VERIFICADO, cadena.estado());
        assertEquals(TipoEvento.INSTALACION, cadena.eventos().get(0).getTipo());
    }

    @Test
    void retiroIntegroDejaEstadoRetirado() {
        EventoCustodia retiro = evento(TipoEvento.RETIRO, "2026-11-11T15:00:00Z", "2026-11-11T15:01:00Z",
                ResultadoEvento.INTEGRO);
        CadenaCustodia cadena = CadenaCustodia.de(List.of(instalacion)).con(retiro);
        assertDoesNotThrow(cadena::validar);
        assertEquals(EstadoPrecinto.RETIRADO, cadena.estado());
    }

    @Test
    void verificacionPosteriorAlRetiroSeRechaza() {
        EventoCustodia retiro = evento(TipoEvento.RETIRO, "2026-11-11T15:00:00Z", "2026-11-11T15:01:00Z",
                ResultadoEvento.INTEGRO);
        EventoCustodia verif = evento(TipoEvento.VERIFICACION, "2026-11-11T16:30:00Z", "2026-11-11T23:14:00Z",
                ResultadoEvento.INTEGRO);
        CadenaCustodia cadena = CadenaCustodia.de(List.of(instalacion, retiro)).con(verif);
        assertThrows(CadenaCustodiaInvalidException.class, cadena::validar);
    }

    @Test
    void segundaInstalacionYSegundoRetiroSeRechazan() {
        EventoCustodia otra = evento(TipoEvento.INSTALACION, "2026-11-09T22:00:00Z", "2026-11-09T22:01:00Z", null);
        assertThrows(CadenaCustodiaInvalidException.class,
                () -> CadenaCustodia.de(List.of(instalacion)).con(otra).validar());
        EventoCustodia r1 = evento(TipoEvento.RETIRO, "2026-11-11T15:00:00Z", "2026-11-11T15:01:00Z", ResultadoEvento.INTEGRO);
        EventoCustodia r2 = evento(TipoEvento.RETIRO, "2026-11-11T16:00:00Z", "2026-11-11T16:01:00Z", ResultadoEvento.INTEGRO);
        assertThrows(CadenaCustodiaInvalidException.class,
                () -> CadenaCustodia.de(List.of(instalacion, r1)).con(r2).validar());
    }

    @Test
    void cadenaVaciaEstaAsignada() {
        assertEquals(EstadoPrecinto.ASIGNADO, CadenaCustodia.de(List.of()).estado());
    }
}
