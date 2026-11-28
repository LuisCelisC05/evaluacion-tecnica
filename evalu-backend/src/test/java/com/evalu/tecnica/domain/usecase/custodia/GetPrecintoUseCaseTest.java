package com.evalu.tecnica.domain.usecase.custodia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.evalu.tecnica.domain.gateway.EventoCustodiaRepositoryGateway;
import com.evalu.tecnica.domain.gateway.PrecintoRepositoryGateway;
import com.evalu.tecnica.domain.model.custodia.EstadoPrecinto;
import com.evalu.tecnica.domain.model.custodia.Precinto;
import com.evalu.tecnica.domain.model.custodia.PrecintoDetail;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.DatoInvalidoException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.PrecintoNotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GetPrecintoUseCaseTest {

    private final PrecintoRepositoryGateway precintos = mock(PrecintoRepositoryGateway.class);
    private final EventoCustodiaRepositoryGateway eventos = mock(EventoCustodiaRepositoryGateway.class);
    private final GetPrecintoUseCase useCase = new GetPrecintoUseCase(precintos, eventos);

    @Test
    void precintoSinEventosEstaAsignado() {
        Serial serial = new Serial("PR204811376");
        when(precintos.findBySerial(serial)).thenReturn(
                Optional.of(new Precinto(1L, serial, "Naviera Pacifico Sur", LocalDate.of(2026, 11, 2))));
        when(eventos.findCadena(serial)).thenReturn(List.of());

        PrecintoDetail d = useCase.execute("PR204811376");

        assertEquals(EstadoPrecinto.ASIGNADO, d.estado());
        assertEquals("Naviera Pacifico Sur", d.cliente());
    }

    @Test
    void inexistenteLanzaNotFound() {
        when(precintos.findBySerial(new Serial("PR310077424"))).thenReturn(Optional.empty());
        assertThrows(PrecintoNotFoundException.class, () -> useCase.execute("PR310077424"));
    }

    @Test
    void serialInvalidoLanzaDatoInvalido() {
        assertThrows(DatoInvalidoException.class, () -> useCase.execute("PR204811529"));
    }
}
