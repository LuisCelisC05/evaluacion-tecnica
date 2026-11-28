package com.evalu.tecnica.domain.usecase.custodia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.evalu.tecnica.domain.gateway.EventoCustodiaRepositoryGateway;
import com.evalu.tecnica.domain.model.custodia.CadenaCustodia;
import com.evalu.tecnica.domain.model.custodia.EventoCustodia;
import com.evalu.tecnica.domain.model.custodia.NuevoEventoDetail;
import com.evalu.tecnica.domain.model.custodia.RegistroEventoResult;
import com.evalu.tecnica.domain.model.custodia.TipoEvento;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.CadenaCustodiaInvalidException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.DatoInvalidoException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.PrecintoNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RegisterEventoCustodiaUseCaseTest {

    private static final Instant AHORA = Instant.parse("2026-11-09T21:21:12Z");

    private EventoCustodiaRepositoryGateway gateway;
    private RegisterEventoCustodiaUseCase useCase;

    @BeforeEach
    void setUp() {
        gateway = mock(EventoCustodiaRepositoryGateway.class);
        useCase = new RegisterEventoCustodiaUseCase(gateway, Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    private static NuevoEventoDetail instalacion(String fecha) {
        return new NuevoEventoDetail("a1f0c3d2-0001-4c1a-9e11-5f2b8d7c6a01", "INSTALACION", fecha, "TAB-031",
                "TKL482", "MSKU4821736", "1094482317", null, null);
    }

    @Test
    void registraEventoValido() {
        when(gateway.registrar(any(), any(), any())).thenAnswer(inv ->
                Optional.of(new RegistroEventoResult(inv.getArgument(1), false)));

        RegistroEventoResult r = useCase.execute("PR204811376", "INS-114", instalacion("2026-11-09T16:20:00-05:00"));

        assertFalse(r.duplicado());
        assertEquals(TipoEvento.INSTALACION, r.evento().getTipo());
        assertEquals(Instant.parse("2026-11-09T21:20:00Z"), r.evento().getFechaHoraEvento());
        assertEquals(AHORA, r.evento().getLlegaEn());
        assertEquals("INS-114", r.evento().getInspector());
    }

    @Test
    void devuelveDuplicadoCuandoElGatewayLoIndica() {
        EventoCustodia existente = EventoCustodia.builder().tipo(TipoEvento.INSTALACION).build();
        when(gateway.registrar(any(), any(), any())).thenReturn(Optional.of(new RegistroEventoResult(existente, true)));

        RegistroEventoResult r = useCase.execute("PR204811376", "INS-114", instalacion("2026-11-09T16:20:00-05:00"));

        assertTrue(r.duplicado());
    }

    @Test
    void serialInvalidoNoLlegaAlGateway() {
        DatoInvalidoException ex = assertThrows(DatoInvalidoException.class,
                () -> useCase.execute("PR204811529", "INS-114", instalacion("2026-11-09T16:20:00-05:00")));
        assertTrue(ex.getErrors().get(0).startsWith("serial:"));
        verify(gateway, never()).registrar(any(), any(), any());
    }

    @Test
    void precintoInexistenteLanzaNotFound() {
        when(gateway.registrar(any(), any(), any())).thenReturn(Optional.empty());
        assertThrows(PrecintoNotFoundException.class,
                () -> useCase.execute("PR310077424", "INS-102", instalacion("2026-11-09T16:20:00-05:00")));
    }

    @Test
    void rechazaHoraFuturaPorEncimaDeLaTolerancia() {
        DatoInvalidoException ex = assertThrows(DatoInvalidoException.class,
                () -> useCase.execute("PR204811376", "INS-114", instalacion("2026-11-09T17:03:00-05:00")));
        assertEquals("fecha_hora_evento: no puede ser posterior a la hora actual del servidor", ex.getErrors().get(0));
    }

    @Test
    void aceptaHoraDentroDeLaTolerancia() {
        when(gateway.registrar(any(), any(), any())).thenAnswer(inv ->
                Optional.of(new RegistroEventoResult(inv.getArgument(1), false)));
        useCase.execute("PR204811376", "INS-114", instalacion("2026-11-09T16:25:00-05:00"));
    }

    @Test
    void acumulaErroresDeCampoYReglasCondicionales() {
        NuevoEventoDetail d = new NuevoEventoDetail("no-uuid", "VERIFICACION", "2026-11-09T16:20:00", "TAB-1",
                "abc123", "MSKU1", "123", "VIOLENTADO", null);
        DatoInvalidoException ex = assertThrows(DatoInvalidoException.class,
                () -> useCase.execute("PR204811376", "INS-114", d));
        String todos = String.join("|", ex.getErrors());
        for (String campo : new String[] {"id_evento:", "fecha_hora_evento:", "origen:", "placa:", "contenedor:",
                "cedula_conductor:", "observacion:"}) {
            assertTrue(todos.contains(campo), campo);
        }
        assertFalse(todos.contains("123"), "no debe repetir el valor rechazado");
    }

    @Test
    void resultadoObligatorioEnVerificacionYProhibidoEnInstalacion() {
        NuevoEventoDetail sinResultado = new NuevoEventoDetail("a1f0c3d2-0002-4c1a-9e11-5f2b8d7c6a02", "RETIRO",
                "2026-11-09T16:20:00-05:00", "TAB-031", "TKL482", "MSKU4821736", "1094482317", null, null);
        assertTrue(assertThrows(DatoInvalidoException.class,
                () -> useCase.execute("PR204811376", "INS-114", sinResultado)).getErrors().get(0).startsWith("resultado:"));
        NuevoEventoDetail conResultado = new NuevoEventoDetail("a1f0c3d2-0001-4c1a-9e11-5f2b8d7c6a01", "INSTALACION",
                "2026-11-09T16:20:00-05:00", "TAB-031", "TKL482", "MSKU4821736", "1094482317", "INTEGRO", null);
        assertTrue(assertThrows(DatoInvalidoException.class,
                () -> useCase.execute("PR204811376", "INS-114", conResultado)).getErrors().get(0).startsWith("resultado:"));
    }

    @Test
    void elValidadorEntregadoAlGatewayAplicaLasReglasDeCadena() {
        when(gateway.registrar(any(), any(), any())).thenReturn(Optional.empty());
        try {
            useCase.execute("PR204811376", "INS-114", instalacion("2026-11-09T16:20:00-05:00"));
        } catch (PrecintoNotFoundException ignored) {
            // solo interesa capturar el validador
        }
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Consumer<CadenaCustodia>> captor = ArgumentCaptor.forClass(Consumer.class);
        ArgumentCaptor<EventoCustodia> evento = ArgumentCaptor.forClass(EventoCustodia.class);
        verify(gateway).registrar(any(), evento.capture(), captor.capture());
        CadenaCustodia dosInstalaciones = CadenaCustodia.of(evento.getValue(), evento.getValue());
        assertThrows(CadenaCustodiaInvalidException.class, () -> captor.getValue().accept(dosInstalaciones));
    }
}
