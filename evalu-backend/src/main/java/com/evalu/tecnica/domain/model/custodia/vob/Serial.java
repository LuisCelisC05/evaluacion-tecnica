package com.evalu.tecnica.domain.model.custodia.vob;

import com.evalu.tecnica.domain.usecase.custodia.exceptions.DatoInvalidoException;
import java.util.regex.Pattern;

/** Serial del precinto: "PR", 8 digitos y un digito verificador (suma de los 8 digitos modulo 10). */
public record Serial(String valor) {

    private static final Pattern FORMATO = Pattern.compile("^PR[0-9]{9}$");

    public static Serial of(String raw) {
        if (raw == null || !FORMATO.matcher(raw).matches()) {
            throw new DatoInvalidoException("serial", "debe tener el formato PR + 8 digitos + digito verificador");
        }
        int suma = 0;
        for (int i = 2; i < 10; i++) {
            suma += raw.charAt(i) - '0';
        }
        int esperado = suma % 10;
        int recibido = raw.charAt(10) - '0';
        if (esperado != recibido) {
            throw new DatoInvalidoException("serial", "digito verificador invalido (esperado " + esperado
                    + ", recibido " + recibido + ")");
        }
        return new Serial(raw);
    }

    @Override
    public String toString() {
        return valor;
    }
}
