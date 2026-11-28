package com.evalu.tecnica.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Los quince eventos de ejemplo del enunciado, en el orden en que llegan. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:integ;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@Import(IntegrationTestConfig.class)
class EventosDeEjemploIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MutableClock clock;

    private static final String BODY = """
            {"id_evento":"%s","tipo":"%s","fecha_hora_evento":"%s","origen":"%s","placa":"%s",
             "contenedor":"%s","cedula_conductor":"%s","resultado":%s,"observacion":%s}""";

    private ResultActions enviar(String idEvento, String serial, String tipo, String fecha, String llega, String origen,
            String inspector, String placa, String contenedor, String cedula, String resultado, String obs)
            throws Exception {
        clock.set(LocalDateTime.parse(llega).toInstant(ZoneOffset.ofHours(-5)));
        String body = BODY.formatted(idEvento, tipo, fecha, origen, placa, contenedor, cedula,
                resultado == null ? "null" : "\"" + resultado + "\"", obs == null ? "null" : "\"" + obs + "\"");
        return mockMvc.perform(post("/api/v1/precintos/" + serial + "/eventos")
                .header("X-Usuario", inspector).header("X-Rol", "INSPECTOR")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void esperar(int n, int http, Boolean duplicado, ResultActions r) throws Exception {
        r.andExpect(status().is(http));
        if (duplicado != null) {
            r.andExpect(jsonPath("$.duplicado").value(duplicado));
        }
    }

    private ResultActions consultar(String serial, String rol) throws Exception {
        return mockMvc.perform(get("/api/v1/precintos/" + serial).header("X-Usuario", "U-1").header("X-Rol", rol));
    }

    @Test
    void losQuinceEventosDeEjemploDanLosResultadosEsperados() throws Exception {
        String a = "PR204811376";
        esperar(1, 201, false, enviar("a1f0c3d2-0001-4c1a-9e11-5f2b8d7c6a01", a, "INSTALACION", "2026-11-09T16:20:00-05:00",
                "2026-11-09T16:21:12", "TAB-031", "INS-114", "TKL482", "MSKU4821736", "1094482317", null, null));
        esperar(2, 201, false, enviar("a1f0c3d2-0002-4c1a-9e11-5f2b8d7c6a02", a, "VERIFICACION", "2026-11-10T07:40:00-05:00",
                "2026-11-10T07:41:05", "TAB-052", "INS-131", "TKL482", "MSKU4821736", "1094482317", "VIOLENTADO",
                "Marcas de corte en el cuerpo del precinto"));
        esperar(3, 201, false, enviar("a1f0c3d2-0003-4c1a-9e11-5f2b8d7c6a03", a, "VERIFICACION", "2026-11-10T05:15:00-05:00",
                "2026-11-10T18:22:03", "TAB-017", "INS-102", "TKL482", "MSKU4821736", "1094482317", "INTEGRO", null));
        esperar(4, 200, true, enviar("a1f0c3d2-0003-4c1a-9e11-5f2b8d7c6a03", a, "VERIFICACION", "2026-11-10T05:15:00-05:00",
                "2026-11-10T18:22:09", "TAB-017", "INS-102", "TKL482", "MSKU4821736", "1094482317", "INTEGRO", null));
        esperar(5, 201, false, enviar("a1f0c3d2-0005-4c1a-9e11-5f2b8d7c6a05", a, "RETIRO", "2026-11-10T08:05:00-05:00",
                "2026-11-10T08:06:40", "TAB-052", "INS-131", "TKL482", "MSKU4821736", "1094482317", "VIOLENTADO",
                "Retiro para inspeccion de la aseguradora"));

        String b = "PR204811523";
        esperar(6, 201, false, enviar("b2e1d4c3-0006-4d2b-8f22-6a3c9e8d7b06", b, "VERIFICACION", "2026-11-12T09:10:00-05:00",
                "2026-11-12T09:12:30", "TAB-044", "INS-120", "WFR615", "TGHU7730215", "79831140", "INTEGRO", null));
        esperar(7, 201, false, enviar("b2e1d4c3-0007-4d2b-8f22-6a3c9e8d7b07", b, "INSTALACION", "2026-11-11T22:40:00-05:00",
                "2026-11-12T18:05:51", "TAB-088", "INS-118", "WFR615", "TGHU7730215", "79831140", null, null));

        String c = "PR204811680";
        esperar(8, 201, false, enviar("c3f2e5d4-0008-4e3c-9a33-7b4d0f9e8c08", c, "INSTALACION", "2026-11-07T14:00:00-05:00",
                "2026-11-07T14:02:10", "garita-web", "INS-207", "SNP731", "CMAU5512087", "1018445902", null, null));
        esperar(9, 201, false, enviar("c3f2e5d4-0009-4e3c-9a33-7b4d0f9e8c09", c, "RETIRO", "2026-11-08T10:00:00-05:00",
                "2026-11-08T10:01:22", "garita-web", "INS-207", "SNP731", "CMAU5512087", "1018445902", "INTEGRO", null));
        esperar(10, 409, null, enviar("c3f2e5d4-0010-4e3c-9a33-7b4d0f9e8c10", c, "VERIFICACION", "2026-11-08T11:30:00-05:00",
                "2026-11-08T18:14:45", "TAB-102", "INS-125", "SNP731", "CMAU5512087", "1018445902", "INTEGRO", null));

        String d = "PR204811747";
        esperar(11, 201, false, enviar("d4a3f6e5-0011-4f4d-8b44-8c5e1a0f9d11", d, "INSTALACION", "2026-11-12T11:00:00-05:00",
                "2026-11-12T11:00:58", "garita-web", "INS-207", "GXT204", "HLXU6603914", "52771083", null, null));
        esperar(12, 201, false, enviar("d4a3f6e5-0012-4f4d-8b44-8c5e1a0f9d12", d, "VERIFICACION", "2026-11-13T06:50:00-05:00",
                "2026-11-13T06:51:37", "TAB-031", "INS-114", "GXT284", "HLXU6603914", "52771083", "INTEGRO", null));

        esperar(13, 422, null, enviar("e5b4a7f6-0013-405e-9c55-9d6f2b1a0e13", "PR204811893", "INSTALACION",
                "2026-11-13T15:40:00-05:00", "2026-11-13T14:58:02", "TAB-063", "INS-140", "KMR908", "SEGU2207641",
                "1143882057", null, null));
        esperar(14, 404, null, enviar("f6c5b8a7-0014-416f-8d66-0e7a3c2b1f14", "PR310077424", "INSTALACION",
                "2026-11-13T09:00:00-05:00", "2026-11-13T09:01:10", "TAB-017", "INS-102", "UVD322", "MSCU9910448",
                "80442915", null, null));
        esperar(15, 422, null, enviar("f6c5b8a7-0015-416f-8d66-0e7a3c2b1f15", "PR204811529", "INSTALACION",
                "2026-11-13T09:05:00-05:00", "2026-11-13T09:06:02", "garita-web", "INS-207", "UVD322", "MSCU9910448",
                "80442915", null, null));

        // Estado final y cadena por serial
        consultar(a, "SUPERVISOR").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("VIOLENTADO"))
                .andExpect(jsonPath("$.cliente").value("Naviera Pacífico Sur"))
                .andExpect(jsonPath("$.eventos.length()").value(4))
                // orden por hora del evento, no por llegada: el evento 3 (05:15) va antes del 2 (07:40)
                .andExpect(jsonPath("$.eventos[0].tipo").value("INSTALACION"))
                .andExpect(jsonPath("$.eventos[1].id_evento").value("a1f0c3d2-0003-4c1a-9e11-5f2b8d7c6a03"))
                .andExpect(jsonPath("$.eventos[2].id_evento").value("a1f0c3d2-0002-4c1a-9e11-5f2b8d7c6a02"))
                .andExpect(jsonPath("$.eventos[3].tipo").value("RETIRO"))
                .andExpect(jsonPath("$.eventos[1].llega_en").exists())
                .andExpect(jsonPath("$.eventos[1].cedula_conductor").value("1094482317"));
        consultar(b, "INSPECTOR").andExpect(jsonPath("$.estado").value("VERIFICADO"))
                .andExpect(jsonPath("$.eventos.length()").value(2))
                .andExpect(jsonPath("$.eventos[0].cedula_conductor").value("****1140"));
        consultar(c, "INSPECTOR").andExpect(jsonPath("$.estado").value("RETIRADO"))
                .andExpect(jsonPath("$.eventos.length()").value(2));
        consultar(d, "INSPECTOR").andExpect(jsonPath("$.estado").value("VERIFICADO"))
                .andExpect(jsonPath("$.eventos[1].placa").value("GXT284"));
        consultar("PR204811893", "INSPECTOR").andExpect(jsonPath("$.estado").value("ASIGNADO"))
                .andExpect(jsonPath("$.eventos.length()").value(0));

        // Mascara por rol, 401 sin encabezados y 422 por serial invalido
        consultar(a, "INSPECTOR").andExpect(jsonPath("$.eventos[0].cedula_conductor").value("******2317"));
        mockMvc.perform(get("/api/v1/precintos/" + a)).andExpect(status().isUnauthorized());
        consultar("PR204811529", "INSPECTOR").andExpect(status().isUnprocessableContent());
        consultar("PR310077424", "INSPECTOR").andExpect(status().isNotFound());
    }
}
