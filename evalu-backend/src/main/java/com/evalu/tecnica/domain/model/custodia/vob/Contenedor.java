package com.evalu.tecnica.domain.model.custodia.vob;

import com.evalu.tecnica.domain.usecase.custodia.exceptions.DatoInvalidoException;
import java.util.regex.Pattern;

public record Contenedor(String valor) {

    private static final Pattern FORMATO = Pattern.compile("^[A-Z]{4}[0-9]{7}$");

    public static Contenedor of(String raw) {
        if (raw == null || !FORMATO.matcher(raw).matches()) {
            throw new DatoInvalidoException("contenedor", "debe tener 4 letras mayusculas y 7 digitos");
        }
        return new Contenedor(raw);
    }
}
