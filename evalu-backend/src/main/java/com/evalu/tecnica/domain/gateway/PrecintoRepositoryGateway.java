package com.evalu.tecnica.domain.gateway;

import com.evalu.tecnica.domain.model.custodia.Precinto;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import java.util.Optional;

public interface PrecintoRepositoryGateway {

    Optional<Precinto> findBySerial(Serial serial);
}
