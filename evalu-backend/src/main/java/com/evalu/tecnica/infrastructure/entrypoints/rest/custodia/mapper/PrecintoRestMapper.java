package com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.mapper;

import com.evalu.tecnica.domain.model.custodia.EventoCustodia;
import com.evalu.tecnica.domain.model.custodia.NuevoEventoDetail;
import com.evalu.tecnica.domain.model.custodia.PrecintoDetail;
import com.evalu.tecnica.domain.model.custodia.RegistroEventoResult;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.AccesoNoAutorizadoException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.AccesoProhibidoException;
import com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.RolUsuario;
import com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.request.RegisterEventoRqDTO;
import com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.response.EventoRsDTO;
import com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.response.PrecintoRsDTO;
import com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.response.RegistroEventoRsDTO;
import org.springframework.stereotype.Component;

@Component
public class PrecintoRestMapper {

    /** 401 si el encabezado esta vacio; 403 si el rol no es reconocido. */
    public RolUsuario toRol(String usuario, String rol) {
        if (usuario == null || usuario.isBlank() || rol == null || rol.isBlank()) {
            throw new AccesoNoAutorizadoException("Faltan los encabezados X-Usuario y X-Rol");
        }
        try {
            return RolUsuario.valueOf(rol.strip());
        } catch (IllegalArgumentException e) {
            throw new AccesoProhibidoException("Rol no permitido");
        }
    }

    public NuevoEventoDetail toDomain(RegisterEventoRqDTO dto) {
        return new NuevoEventoDetail(dto.getIdEvento(), dto.getTipo(), dto.getFechaHoraEvento(), dto.getOrigen(),
                dto.getPlaca(), dto.getContenedor(), dto.getCedulaConductor(), dto.getResultado(),
                dto.getObservacion());
    }

    public RegistroEventoRsDTO toRegistroResponse(RegistroEventoResult result, RolUsuario rol) {
        return new RegistroEventoRsDTO(result.duplicado(), toEventoResponse(result.evento(), rol));
    }

    public PrecintoRsDTO toPrecintoResponse(PrecintoDetail detail, RolUsuario rol) {
        return PrecintoRsDTO.builder()
                .serial(detail.serial().valor())
                .cliente(detail.cliente())
                .estado(detail.estado().name())
                .eventos(detail.eventos().stream().map(e -> toEventoResponse(e, rol)).toList())
                .build();
    }

    /** El INSPECTOR recibe la cedula con solo los ultimos 4 digitos; el SUPERVISOR, completa. */
    public EventoRsDTO toEventoResponse(EventoCustodia e, RolUsuario rol) {
        String cedula = rol == RolUsuario.SUPERVISOR
                ? e.getCedulaConductor().valor()
                : e.getCedulaConductor().masked();
        return EventoRsDTO.builder()
                .idEvento(e.getIdEvento().toString())
                .tipo(e.getTipo().name())
                .fechaHoraEvento(e.getFechaHoraEvento())
                .llegaEn(e.getLlegaEn())
                .origen(e.getOrigen())
                .inspector(e.getInspector())
                .placa(e.getPlaca().valor())
                .contenedor(e.getContenedor().valor())
                .cedulaConductor(cedula)
                .resultado(e.getResultado() == null ? null : e.getResultado().name())
                .observacion(e.getObservacion())
                .build();
    }
}
