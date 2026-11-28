package com.evalu.tecnica.domain.model.custodia.vob;

import com.evalu.tecnica.domain.usecase.custodia.exceptions.DatoInvalidoException;
import java.util.regex.Pattern;

public record Placa(String valor) {

    private static final Pattern FORMATO = Pattern.compile("^[A-Z]{3}[0-9]{3}$");

    public static Placa of(String raw) {
        if (raw == null || !FORMATO.matcher(raw).matches()) {
            throw new DatoInvalidoException("placa", "debe tener 3 letras mayusculas y 3 digitos");
        }
        return new Placa(raw);
    }
}
