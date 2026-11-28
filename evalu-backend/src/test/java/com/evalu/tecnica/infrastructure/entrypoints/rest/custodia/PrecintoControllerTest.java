package com.evalu.tecnica.infrastructure.entrypoints.rest.custodia;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evalu.tecnica.domain.model.custodia.EstadoPrecinto;
import com.evalu.tecnica.domain.model.custodia.EventoCustodia;
import com.evalu.tecnica.domain.model.custodia.PrecintoDetail;
import com.evalu.tecnica.domain.model.custodia.RegistroEventoResult;
import com.evalu.tecnica.domain.model.custodia.TipoEvento;
import com.evalu.tecnica.domain.model.custodia.vob.CedulaConductor;
import com.evalu.tecnica.domain.model.custodia.vob.Contenedor;
import com.evalu.tecnica.domain.model.custodia.vob.Placa;
import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import com.evalu.tecnica.domain.usecase.custodia.GetPrecintoUseCase;
import com.evalu.tecnica.domain.usecase.custodia.RegisterEventoCustodiaUseCase;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.CadenaCustodiaInvalidException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.DatoInvalidoException;
import com.evalu.tecnica.domain.usecase.custodia.exceptions.PrecintoNotFoundException;
import com.evalu.tecnica.infrastructure.entrypoints.rest.custodia.mapper.PrecintoRestMapper;
import com.evalu.tecnica.infrastructure.entrypoints.rest.handler.GlobalExceptionHandler;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PrecintoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, PrecintoRestMapper.class})
@ExtendWith(OutputCaptureExtension.class)
class PrecintoControllerTest {

    private static final String URL = "/api/v1/precintos/PR204811376/eventos";
    private static final String CEDULA = "1094482317";
    private static final String BODY = """
            {"id_evento":"a1f0c3d2-0001-4c1a-9e11-5f2b8d7c6a01","tipo":"INSTALACION",
             "fecha_hora_evento":"2026-11-09T16:20:00-05:00","origen":"TAB-031","placa":"%s",
             "contenedor":"MSKU4821736","cedula_conductor":"%s"}""";

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private RegisterEventoCustodiaUseCase registerUseCase;
    @MockitoBean
    private GetPrecintoUseCase getUseCase;

    private static EventoCustodia evento() {
        return EventoCustodia.builder().id(1L).idEvento(UUID.fromString("a1f0c3d2-0001-4c1a-9e11-5f2b8d7c6a01"))
                .serial(new Serial("PR204811376")).tipo(TipoEvento.INSTALACION)
                .fechaHoraEvento(Instant.parse("2026-11-09T21:20:00Z")).llegaEn(Instant.parse("2026-11-09T21:21:12Z"))
                .origen("TAB-031").inspector("INS-114").placa(new Placa("TKL482"))
                .contenedor(new Contenedor("MSKU4821736")).cedulaConductor(new CedulaConductor(CEDULA)).build();
    }

    private org.springframework.test.web.servlet.ResultActions registrar(String rol, String placa) throws Exception {
        return mockMvc.perform(post(URL).header("X-Usuario", "INS-114").header("X-Rol", rol)
                .contentType(MediaType.APPLICATION_JSON).content(BODY.formatted(placa, CEDULA)));
    }

    @Test
    void registroNuevoDevuelve201ConCedulaEnmascarada() throws Exception {
        when(registerUseCase.execute(eq("PR204811376"), eq("INS-114"), any()))
                .thenReturn(new RegistroEventoResult(evento(), false));

        registrar("INSPECTOR", "TKL482")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.duplicado").value(false))
                .andExpect(jsonPath("$.evento.cedula_conductor").value("******2317"))
                .andExpect(jsonPath("$.evento.id_evento").value("a1f0c3d2-0001-4c1a-9e11-5f2b8d7c6a01"));
    }

    @Test
    void reenvioDevuelve200ConDuplicadoTrue() throws Exception {
        when(registerUseCase.execute(any(), any(), any())).thenReturn(new RegistroEventoResult(evento(), true));
        registrar("INSPECTOR", "TKL482").andExpect(status().isOk()).andExpect(jsonPath("$.duplicado").value(true));
    }

    @Test
    void placaInvalidaDevuelve422ConCampoYSinElValor() throws Exception {
        registrar("INSPECTOR", "tkl48").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0]").value("placa: debe tener 3 letras mayusculas y 3 digitos"));
    }

    @Test
    void errorDelDominioDeValoresDevuelve422() throws Exception {
        when(registerUseCase.execute(any(), any(), any())).thenThrow(new DatoInvalidoException("serial", "invalido"));
        registrar("INSPECTOR", "TKL482").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0]").value("serial: invalido"));
    }

    @Test
    void sinEncabezadosDevuelve401() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(BODY.formatted("TKL482", CEDULA)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/precintos/PR204811376")).andExpect(status().isUnauthorized());
    }

    @Test
    void supervisorNoRegistra403() throws Exception {
        registrar("SUPERVISOR", "TKL482").andExpect(status().isForbidden());
    }

    @Test
    void precintoInexistenteDevuelve404() throws Exception {
        when(registerUseCase.execute(any(), any(), any())).thenThrow(new PrecintoNotFoundException("PR310077424"));
        registrar("INSPECTOR", "TKL482").andExpect(status().isNotFound());
    }

    @Test
    void reglaDeCadenaDevuelve409() throws Exception {
        when(registerUseCase.execute(any(), any(), any())).thenThrow(new CadenaCustodiaInvalidException("regla"));
        registrar("INSPECTOR", "TKL482").andExpect(status().isConflict()).andExpect(jsonPath("$.errors[0]").value("regla"));
    }

    @Test
    void consultaEnmascaraPorRol() throws Exception {
        when(getUseCase.execute("PR204811376")).thenReturn(new PrecintoDetail(new Serial("PR204811376"),
                "Naviera Pacifico Sur", EstadoPrecinto.INSTALADO, List.of(evento())));

        mockMvc.perform(get("/api/v1/precintos/PR204811376").header("X-Usuario", "INS-114").header("X-Rol", "INSPECTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INSTALADO"))
                .andExpect(jsonPath("$.eventos[0].cedula_conductor").value("******2317"))
                .andExpect(jsonPath("$.eventos[0].llega_en").exists());
        mockMvc.perform(get("/api/v1/precintos/PR204811376").header("X-Usuario", "SUP-1").header("X-Rol", "SUPERVISOR"))
                .andExpect(jsonPath("$.eventos[0].cedula_conductor").value(CEDULA));
    }

    @Test
    void laCedulaNoApareceEnLosRegistrosAlFallarLaValidacion(CapturedOutput output) throws Exception {
        registrar("INSPECTOR", "tkl48").andExpect(status().isUnprocessableContent());
        assertFalse(output.getAll().contains(CEDULA), "la cedula no debe aparecer en el log");
    }
}
