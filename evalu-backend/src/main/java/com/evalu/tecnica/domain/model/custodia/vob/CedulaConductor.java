package com.evalu.tecnica.domain.model.custodia.vob;

import com.evalu.tecnica.domain.usecase.custodia.exceptions.DatoInvalidoException;
import java.util.regex.Pattern;

/** Dato personal. {@code toString()} no revela el numero para que no llegue a registros. */
public record CedulaConductor(String valor) {

    private static final Pattern FORMATO = Pattern.compile("^[0-9]{6,10}$");

    public static CedulaConductor of(String raw) {
        if (raw == null || !FORMATO.matcher(raw).matches()) {
            throw new DatoInvalidoException("cedula_conductor", "debe tener entre 6 y 10 digitos");
        }
        return new CedulaConductor(raw);
    }

    /** Solo los ultimos 4 digitos; el resto se reemplaza por asteriscos. */
    public String masked() {
        return "*".repeat(valor.length() - 4) + valor.substring(valor.length() - 4);
    }

    @Override
    public String toString() {
        return "CedulaConductor[***]";
    }
}
