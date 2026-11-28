package com.evalu.tecnica.infrastructure.entrypoints.rest.custodia;

import com.evalu.tecnica.domain.model.custodia.PrecintoDetail;
import com.evalu.tecnica.domain.model.custodia.RegistroEventoResult;
import com.evalu.tecnica.domain.usecase.custodia.GetPrecintoUseCase;
import com.evalu.tecnica.domain.usecase.custodia.RegisterEventoCustodiaUseCase;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.AccesoProhibidoException;
import com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.mapper.PrecintoRestMapper;
import com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.request.RegisterEventoRqDTO;
import com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.response.PrecintoRsDTO;
import com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.response.RegistroEventoRsDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Los encabezados se declaran antes del cuerpo para que la falta de identidad (401) se detecte antes
 * que la validacion del cuerpo (422).
 */
@RestController
@RequestMapping("/api/v1/precintos")
@RequiredArgsConstructor
@Validated
public class PrecintoController {

    private final RegisterEventoCustodiaUseCase registerEventoUseCase;
    private final GetPrecintoUseCase getPrecintoUseCase;
    private final PrecintoRestMapper mapper;

    @PostMapping("/{serial}/eventos")
    public ResponseEntity<RegistroEventoRsDTO> registrar(
            @RequestHeader("X-Usuario") String usuario,
            @RequestHeader("X-Rol") String rol,
            @PathVariable String serial,
            @Valid @RequestBody RegisterEventoRqDTO body) {
        RolUsuario rolUsuario = mapper.toRol(usuario, rol);
        if (rolUsuario != RolUsuario.INSPECTOR) {
            throw new AccesoProhibidoException("Solo el rol INSPECTOR registra eventos");
        }
        RegistroEventoResult result = registerEventoUseCase.execute(serial, usuario.strip(), mapper.toDomain(body));
        HttpStatus status = result.duplicado() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(mapper.toRegistroResponse(result, rolUsuario));
    }

    @GetMapping("/{serial}")
    public ResponseEntity<PrecintoRsDTO> consultar(
            @RequestHeader("X-Usuario") String usuario,
            @RequestHeader("X-Rol") String rol,
            @PathVariable String serial) {
        RolUsuario rolUsuario = mapper.toRol(usuario, rol);
        PrecintoDetail detail = getPrecintoUseCase.execute(serial);
        return ResponseEntity.ok(mapper.toPrecintoResponse(detail, rolUsuario));
    }
}
