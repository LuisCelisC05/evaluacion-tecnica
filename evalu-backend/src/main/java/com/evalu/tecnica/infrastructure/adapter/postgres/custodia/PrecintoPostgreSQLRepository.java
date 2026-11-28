package com.evalu.tecnica.infrastructure.adapter.postgres.custodia;

import com.evalu.tecnica.domain.gateway.PrecintoRepositoryGateway;
import com.evalu.tecnica.domain.model.custodia.Precinto;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.infrastructure.adapter.postgres.custodia.exceptions.PrecintoRepositoryException;
import com.evalu.tecnica.infrastructure.adapter.postgres.mapper.PrecintoMapper;
import com.evalu.tecnica.infrastructure.adapter.postgres.repository.PrecintoRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PrecintoPostgreSQLRepository implements PrecintoRepositoryGateway {

    private final PrecintoRepository repository;
    private final PrecintoMapper mapper;

    @Override
    public Optional<Precinto> findBySerial(Serial serial) {
        try {
            return repository.findBySerial(serial.valor()).map(mapper::toDomain);
        } catch (RuntimeException e) {
            throw new PrecintoRepositoryException("Error consultando el precinto", e);
        }
    }
}
