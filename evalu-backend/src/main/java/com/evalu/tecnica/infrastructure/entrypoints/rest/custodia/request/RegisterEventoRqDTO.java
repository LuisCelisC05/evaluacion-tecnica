package com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * Cuerpo del registro de evento. Los mensajes se prefijan con el nombre del campo en el handler
 * ({@code campo: mensaje}). El inspector no viene en el cuerpo: sale de X-Usuario.
 * Las reglas entre campos (resultado, observacion) las aplica el caso de uso.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(onlyExplicitlyIncluded = true)
public class RegisterEventoRqDTO {

    @JsonProperty("id_evento")
    @NotBlank(message = "es obligatorio")
    @ToString.Include
    private String idEvento;

    @NotBlank(message = "es obligatorio")
    @Pattern(regexp = "INSTALACION|VERIFICACION|RETIRO", message = "valor no permitido")
    @ToString.Include
    private String tipo;

    @JsonProperty("fecha_hora_evento")
    @NotBlank(message = "es obligatorio")
    private String fechaHoraEvento;

    @NotBlank(message = "es obligatorio")
    @Pattern(regexp = "TAB-[0-9]{3}|garita-web", message = "debe ser TAB-nnn o garita-web")
    private String origen;

    @NotBlank(message = "es obligatorio")
    @Pattern(regexp = "[A-Z]{3}[0-9]{3}", message = "debe tener 3 letras mayusculas y 3 digitos")
    private String placa;

    @NotBlank(message = "es obligatorio")
    @Pattern(regexp = "[A-Z]{4}[0-9]{7}", message = "debe tener 4 letras mayusculas y 7 digitos")
    private String contenedor;

    @JsonProperty("cedula_conductor")
    @NotBlank(message = "es obligatorio")
    @Pattern(regexp = "[0-9]{6,10}", message = "debe tener entre 6 y 10 digitos")
    private String cedulaConductor;

    @Pattern(regexp = "INTEGRO|VIOLENTADO", message = "valor no permitido")
    private String resultado;

    @Size(max = 500, message = "no puede superar 500 caracteres")
    private String observacion;
}
