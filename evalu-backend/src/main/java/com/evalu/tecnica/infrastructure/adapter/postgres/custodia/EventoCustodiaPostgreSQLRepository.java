package com.evalu.tecnica.infrastructure.adapter.postgres.custodia;

import com.evalu.tecnica.domain.gateway.EventoCustodiaRepositoryGateway;
import com.evalu.tecnica.domain.model.custodia.CadenaCustodia;
import com.evalu.tecnica.domain.model.custodia.EventoCustodia;
import com.evalu.tecnica.domain.model.custodia.RegistroEventoResult;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.domain.usecase.DomainException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.EventoIdConflictException;
import com.evalu.tecnica.infrastructure.adapter.postgres.custodia.exceptions.EventoCustodiaRepositoryException;
import com.evalu.tecnica.infrastructure.adapter.postgres.entity.EventoCustodiaJpa;
import com.evalu.tecnica.infrastructure.adapter.postgres.entity.PrecintoJpa;
import com.evalu.tecnica.infrastructure.adapter.postgres.mapper.EventoCustodiaMapper;
import com.evalu.tecnica.infrastructure.adapter.postgres.repository.EventoCustodiaRepository;
import com.evalu.tecnica.infrastructure.adapter.postgres.repository.PrecintoRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Registro atomico: una transaccion bloquea el precinto, busca el id_evento, valida la cadena con el
 * evento incluido e inserta. {@code UNIQUE(id_evento)} es la red de seguridad (por ejemplo, el mismo
 * id_evento llegando a dos precintos distintos); la violacion se resuelve en una transaccion nueva
 * porque la sesion de la fallida queda inutilizable. Se usa {@link TransactionTemplate} y no
 * {@code @Transactional} para poder capturar esa violacion fuera de la transaccion que la sufre.
 */
@Component
@RequiredArgsConstructor
public class EventoCustodiaPostgreSQLRepository implements EventoCustodiaRepositoryGateway {

    private final EventoCustodiaRepository eventoRepository;
    private final PrecintoRepository precintoRepository;
    private final EventoCustodiaMapper mapper;
    private final TransactionTemplate tx;

    @Override
    public List<EventoCustodia> findCadena(Serial serial) {
        try {
            return eventoRepository.findCadenaBySerial(serial.valor()).stream().map(mapper::toDomain).toList();
        } catch (RuntimeException e) {
            throw new EventoCustodiaRepositoryException("Error consultando la cadena de custodia", e);
        }
    }

    @Override
    public Optional<RegistroEventoResult> registrar(Serial serial, EventoCustodia evento,
            Consumer<CadenaCustodia> validador) {
        try {
            try {
                return tx.execute(status -> registrarEnTransaccion(serial, evento, validador));
            } catch (DataIntegrityViolationException e) {
                return Optional.of(tx.execute(status -> buscarExistente(serial, evento.getIdEvento()))
                        .orElseThrow(() -> e));
            }
        } catch (DomainException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new EventoCustodiaRepositoryException("Error registrando el evento de custodia", e);
        }
    }

    private Optional<RegistroEventoResult> registrarEnTransaccion(Serial serial, EventoCustodia evento,
            Consumer<CadenaCustodia> validador) {
        Optional<PrecintoJpa> precinto = precintoRepository.findBySerialForUpdate(serial.valor());
        if (precinto.isEmpty()) {
            return Optional.empty();
        }
        Optional<RegistroEventoResult> existente = buscarExistente(serial, evento.getIdEvento());
        if (existente.isPresent()) {
            return existente;
        }
        List<EventoCustodia> actuales = eventoRepository.findCadenaBySerial(serial.valor()).stream()
                .map(mapper::toDomain).toList();
        validador.accept(CadenaCustodia.de(actuales).con(evento));
        EventoCustodiaJpa guardado = eventoRepository.saveAndFlush(mapper.toJpa(evento, precinto.get()));
        return Optional.of(new RegistroEventoResult(mapper.toDomain(guardado), false));
    }

    /** Evento ya registrado con ese id_evento; 409 si pertenece a otro precinto. */
    private Optional<RegistroEventoResult> buscarExistente(Serial serial, UUID idEvento) {
        return eventoRepository.findByIdEvento(idEvento).map(existente -> {
            if (!existente.getPrecinto().getSerial().equals(serial.valor())) {
                throw new EventoIdConflictException();
            }
            return new RegistroEventoResult(mapper.toDomain(existente), true);
        });
    }
}
