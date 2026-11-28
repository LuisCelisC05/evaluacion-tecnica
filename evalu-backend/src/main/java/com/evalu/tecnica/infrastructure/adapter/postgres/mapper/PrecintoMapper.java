package com.evalu.tecnica.infrastructure.adapter.postgres.mapper;

import com.evalu.tecnica.domain.model.custodia.Precinto;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.infrastructure.adapter.postgres.entity.PrecintoJpa;
import org.springframework.stereotype.Component;

@Component
public class PrecintoMapper {

    public Precinto toDomain(PrecintoJpa jpa) {
        return new Precinto(jpa.getId(), new Serial(jpa.getSerial()), jpa.getCliente(), jpa.getFechaAsignacion());
    }
}
