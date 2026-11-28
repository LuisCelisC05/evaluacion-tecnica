package com.evalu.tecnica.domain.usecase.custodia;

import com.evalu.tecnica.domain.gateway.EventoCustodiaRepositoryGateway;
import com.evalu.tecnica.domain.gateway.PrecintoRepositoryGateway;
import com.evalu.tecnica.domain.model.custodia.CadenaCustodia;
import com.evalu.tecnica.domain.model.custodia.Precinto;
import com.evalu.tecnica.domain.model.custodia.PrecintoDetail;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.PrecintoNotFoundException;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class GetPrecintoUseCase {

    private final PrecintoRepositoryGateway precintoGateway;
    private final EventoCustodiaRepositoryGateway eventoGateway;

    public PrecintoDetail execute(String serialRaw) {
        Serial serial = Serial.of(serialRaw);
        Precinto precinto = precintoGateway.findBySerial(serial)
                .orElseThrow(() -> new PrecintoNotFoundException(serial.valor()));
        CadenaCustodia cadena = CadenaCustodia.de(eventoGateway.findCadena(serial));
        return new PrecintoDetail(precinto.serial(), precinto.cliente(), cadena.estado(), cadena.eventos());
    }
}
