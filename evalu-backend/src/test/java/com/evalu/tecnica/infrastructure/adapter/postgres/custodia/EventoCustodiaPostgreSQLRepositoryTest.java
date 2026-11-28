package com.evalu.tecnica.infrastructure.adapter.postgres.custodia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.evalu.tecnica.domain.model.custodia.EventoCustodia;
import com.evalu.tecnica.domain.model.custodia.RegistroEventoResult;
import com.evalu.tecnica.domain.model.custodia.ResultadoEvento;
import com.evalu.tecnica.domain.model.custodia.TipoEvento;
import com.evalu.tecnica.domain.model.custodia.vob.CedulaConductor;
import com.evalu.tecnica.domain.model.custodia.vob.Contenedor;
import com.evalu.tecnica.domain.model.custodia.vob.Placa;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.CadenaCustodiaInvalidException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.EventoIdConflictException;
import com.evalu.tecnica.infrastructure.adapter.postgres.entity.PrecintoJpa;
import com.evalu.tecnica.infrastructure.adapter.postgres.mapper.EventoCustodiaMapper;
import com.evalu.tecnica.infrastructure.adapter.postgres.mapper.PrecintoMapper;
import com.evalu.tecnica.infrastructure.adapter.postgres.repository.PrecintoRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Sin transaccion de prueba: el adaptador maneja las suyas y la violacion de unicidad lo exige. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({EventoCustodiaPostgreSQLRepository.class, PrecintoPostgreSQLRepository.class,
        EventoCustodiaMapper.class, PrecintoMapper.class})
class EventoCustodiaPostgreSQLRepositoryTest {

    @Autowired
    private EventoCustodiaPostgreSQLRepository repo;
    @Autowired
    private PrecintoRepository precintos;

    private Serial nuevoPrecinto(String serial) {
        precintos.save(PrecintoJpa.builder().serial(serial).cliente("Cliente").fechaAsignacion(LocalDate.now()).build());
        return new Serial(serial);
    }

    private EventoCustodia evento(Serial serial, UUID id, String hora, String llegada) {
        return EventoCustodia.builder().idEvento(id).serial(serial).tipo(TipoEvento.VERIFICACION)
                .fechaHoraEvento(Instant.parse(hora)).llegaEn(Instant.parse(llegada)).origen("TAB-001")
                .inspector("INS-1").placa(new Placa("ABC123")).contenedor(new Contenedor("MSKU4821736"))
                .cedulaConductor(new CedulaConductor("1094482317")).resultado(ResultadoEvento.INTEGRO).build();
    }

    @Test
    void mismoIdEventoSeRegistraUnaVezYElReenvioEsDuplicado() {
        Serial s = nuevoPrecinto("PRTEST00001");
        UUID id = UUID.randomUUID();
        EventoCustodia e = evento(s, id, "2026-11-10T10:00:00Z", "2026-11-10T10:01:00Z");

        RegistroEventoResult primero = repo.registrar(s, e, c -> { }).orElseThrow();
        RegistroEventoResult segundo = repo.registrar(s, e, c -> { }).orElseThrow();

        assertFalse(primero.duplicado());
        assertTrue(segundo.duplicado());
        assertEquals(primero.evento().getId(), segundo.evento().getId());
        assertEquals(1, repo.findCadena(s).size());
    }

    @Test
    void mismoIdEventoEnOtroPrecintoEsConflicto() {
        Serial a = nuevoPrecinto("PRTEST00002");
        Serial b = nuevoPrecinto("PRTEST00003");
        UUID id = UUID.randomUUID();
        repo.registrar(a, evento(a, id, "2026-11-10T10:00:00Z", "2026-11-10T10:01:00Z"), c -> { });

        assertThrows(EventoIdConflictException.class,
                () -> repo.registrar(b, evento(b, id, "2026-11-10T10:00:00Z", "2026-11-10T10:01:00Z"), c -> { }));
    }

    @Test
    void precintoInexistenteDevuelveVacio() {
        Serial s = new Serial("PRTEST99999");
        Optional<RegistroEventoResult> r = repo.registrar(s,
                evento(s, UUID.randomUUID(), "2026-11-10T10:00:00Z", "2026-11-10T10:01:00Z"), c -> { });
        assertTrue(r.isEmpty());
    }

    @Test
    void validadorQueFallaNoInsertaYPropagaLaExcepcion() {
        Serial s = nuevoPrecinto("PRTEST00004");
        EventoCustodia e = evento(s, UUID.randomUUID(), "2026-11-10T10:00:00Z", "2026-11-10T10:01:00Z");
        assertThrows(CadenaCustodiaInvalidException.class, () -> repo.registrar(s, e, c -> {
            throw new CadenaCustodiaInvalidException("regla");
        }));
        assertTrue(repo.findCadena(s).isEmpty());
    }

    @Test
    void cadenaSeEntregaOrdenadaPorHoraDelEventoNoPorLlegada() {
        Serial s = nuevoPrecinto("PRTEST00005");
        repo.registrar(s, evento(s, UUID.randomUUID(), "2026-11-10T12:00:00Z", "2026-11-10T12:01:00Z"), c -> { });
        repo.registrar(s, evento(s, UUID.randomUUID(), "2026-11-10T08:00:00Z", "2026-11-10T20:00:00Z"), c -> { });

        List<EventoCustodia> cadena = repo.findCadena(s);

        assertEquals(Instant.parse("2026-11-10T08:00:00Z"), cadena.get(0).getFechaHoraEvento());
        assertEquals(Instant.parse("2026-11-10T12:00:00Z"), cadena.get(1).getFechaHoraEvento());
    }
}
