package com.evalu.tecnica.domain.usecase.custodia;

import com.evalu.tecnica.domain.gateway.EventoCustodiaRepositoryGateway;
import com.evalu.tecnica.domain.model.custodia.CadenaCustodia;
import com.evalu.tecnica.domain.model.custodia.EventoCustodia;
import com.evalu.tecnica.domain.model.custodia.NuevoEventoDetail;
import com.evalu.tecnica.domain.model.custodia.RegistroEventoResult;
import com.evalu.tecnica.domain.model.custodia.ResultadoEvento;
import com.evalu.tecnica.domain.model.custodia.TipoEvento;
import com.evalu.tecnica.domain.model.custodia.vob.CedulaConductor;
import com.evalu.tecnica.domain.model.custodia.vob.Contenedor;
import com.evalu.tecnica.domain.model.custodia.vob.Placa;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.DatoInvalidoException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.PrecintoNotFoundException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;

/**
 * Registra un evento en la cadena de custodia. Valida los valores (regla 4 incluida), delega en el
 * gateway la operacion atomica (bloqueo, idempotencia, reglas de cadena, insercion) y devuelve si
 * el evento ya estaba registrado.
 */
@RequiredArgsConstructor
public class RegisterEventoCustodiaUseCase {

    static final Duration TOLERANCIA_FUTURO = Duration.ofMinutes(5);
    private static final Pattern ORIGEN = Pattern.compile("^(TAB-[0-9]{3}|garita-web)$");
    private static final int MAX_OBSERVACION = 500;
    private static final int MAX_INSPECTOR = 30;

    private final EventoCustodiaRepositoryGateway gateway;
    private final Clock clock;

    public RegistroEventoResult execute(String serialRaw, String inspector, NuevoEventoDetail d) {
        List<String> errors = new ArrayList<>();
        Serial serial = capturar(errors, () -> Serial.of(serialRaw));
        UUID idEvento = capturar(errors, () -> parseUuid(d.idEvento()));
        TipoEvento tipo = capturar(errors, () -> parseEnum(TipoEvento.class, "tipo", d.tipo()));
        Instant fecha = capturar(errors, () -> parseFecha(d.fechaHoraEvento()));
        String origen = capturar(errors, () -> validarOrigen(d.origen()));
        Placa placa = capturar(errors, () -> Placa.of(d.placa()));
        Contenedor contenedor = capturar(errors, () -> Contenedor.of(d.contenedor()));
        CedulaConductor cedula = capturar(errors, () -> CedulaConductor.of(d.cedulaConductor()));
        ResultadoEvento resultado = capturar(errors, () -> parseResultado(tipo, d.resultado()));
        String observacion = capturar(errors, () -> validarObservacion(resultado, d.observacion()));
        String insp = capturar(errors, () -> validarInspector(inspector));
        Instant ahora = clock.instant();
        if (fecha != null && fecha.isAfter(ahora.plus(TOLERANCIA_FUTURO))) {
            errors.add("fecha_hora_evento: no puede ser posterior a la hora actual del servidor");
        }
        if (!errors.isEmpty()) {
            throw new DatoInvalidoException(errors);
        }

        EventoCustodia evento = EventoCustodia.builder()
                .idEvento(idEvento).serial(serial).tipo(tipo).fechaHoraEvento(fecha).llegaEn(ahora)
                .origen(origen).inspector(insp).placa(placa).contenedor(contenedor)
                .cedulaConductor(cedula).resultado(resultado).observacion(observacion)
                .build();
        Consumer<CadenaCustodia> validador = CadenaCustodia::validar;
        return gateway.registrar(serial, evento, validador)
                .orElseThrow(() -> new PrecintoNotFoundException(serial.valor()));
    }

    private static <T> T capturar(List<String> errors, Supplier<T> supplier) {
        try {
            return supplier.get();
        } catch (DatoInvalidoException e) {
            errors.addAll(e.getErrors());
            return null;
        }
    }

    private static UUID parseUuid(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (RuntimeException e) {
            throw new DatoInvalidoException("id_evento", "debe ser un UUID valido");
        }
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String campo, String raw) {
        try {
            return Enum.valueOf(type, raw);
        } catch (RuntimeException e) {
            throw new DatoInvalidoException(campo, "valor no permitido");
        }
    }

    private static Instant parseFecha(String raw) {
        try {
            return OffsetDateTime.parse(raw).toInstant();
        } catch (RuntimeException e) {
            throw new DatoInvalidoException("fecha_hora_evento", "debe ser una fecha y hora ISO 8601 con zona");
        }
    }

    private static String validarOrigen(String raw) {
        if (raw == null || !ORIGEN.matcher(raw).matches()) {
            throw new DatoInvalidoException("origen", "debe ser TAB-nnn o garita-web");
        }
        return raw;
    }

    private static ResultadoEvento parseResultado(TipoEvento tipo, String raw) {
        boolean vacio = raw == null || raw.isBlank();
        if (tipo == TipoEvento.INSTALACION) {
            if (!vacio) {
                throw new DatoInvalidoException("resultado", "no aplica en una instalacion");
            }
            return null;
        }
        if (vacio) {
            if (tipo == null) {
                return null;
            }
            throw new DatoInvalidoException("resultado", "es obligatorio en verificacion y retiro");
        }
        return parseEnum(ResultadoEvento.class, "resultado", raw);
    }

    private static String validarObservacion(ResultadoEvento resultado, String raw) {
        String obs = raw == null || raw.isBlank() ? null : raw.strip();
        if (obs != null && obs.length() > MAX_OBSERVACION) {
            throw new DatoInvalidoException("observacion", "no puede superar 500 caracteres");
        }
        if (resultado == ResultadoEvento.VIOLENTADO && obs == null) {
            throw new DatoInvalidoException("observacion", "es obligatoria cuando el resultado es VIOLENTADO");
        }
        return obs;
    }

    private static String validarInspector(String raw) {
        if (raw == null || raw.isBlank() || raw.length() > MAX_INSPECTOR) {
            throw new DatoInvalidoException("X-Usuario", "debe tener entre 1 y 30 caracteres");
        }
        return raw;
    }
}
