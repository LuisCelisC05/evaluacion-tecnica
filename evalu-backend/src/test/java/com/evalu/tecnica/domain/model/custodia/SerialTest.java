package com.evalu.tecnica.domain.model.custodia;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.evalu.tecnica.domain.model.custodia.vob.CedulaConductor;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.DatoInvalidoException;
import org.junit.jupiter.api.Test;

class SerialTest {

    @Test
    void aceptaSerialesDeEjemplo() {
        assertDoesNotThrow(() -> Serial.of("PR204811376"));
        assertDoesNotThrow(() -> Serial.of("PR310077424"));
    }

    @Test
    void rechazaDigitoVerificadorInvalido() {
        DatoInvalidoException ex = assertThrows(DatoInvalidoException.class, () -> Serial.of("PR204811529"));
        assertEquals("serial: digito verificador invalido (esperado 3, recibido 9)", ex.getErrors().get(0));
    }

    @Test
    void rechazaFormatoInvalido() {
        assertThrows(DatoInvalidoException.class, () -> Serial.of("XX204811376"));
        assertThrows(DatoInvalidoException.class, () -> Serial.of("PR2048113"));
        assertThrows(DatoInvalidoException.class, () -> Serial.of(null));
    }

    @Test
    void cedulaSeEnmascaraYNoApareceEnToString() {
        CedulaConductor c = CedulaConductor.of("1094482317");
        assertEquals("******2317", c.masked());
        assertEquals("****1140", CedulaConductor.of("79831140").masked());
        assertEquals(false, c.toString().contains("2317"));
    }
}
