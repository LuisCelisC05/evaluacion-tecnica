package com.evalu.tecnica.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** El mismo id_evento enviado a la vez desde 20 hilos queda una sola vez. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:integ;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@Import(IntegrationTestConfig.class)
class ConcurrenciaIntegrationTest {

    private static final int HILOS = 20;
    private static final String BODY = """
            {"id_evento":"11111111-2222-4333-8444-555555555555","tipo":"INSTALACION",
             "fecha_hora_evento":"2026-11-13T09:00:00-05:00","origen":"TAB-017","placa":"UVD322",
             "contenedor":"MSCU9910448","cedula_conductor":"80442915"}""";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MutableClock clock;

    @Test
    void mismoIdEventoConcurrenteQuedaUnaSolaVez() throws Exception {
        clock.set(Instant.parse("2026-11-13T14:01:00Z"));
        ExecutorService pool = Executors.newFixedThreadPool(HILOS);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Integer>> resultados = new ArrayList<>();
        for (int i = 0; i < HILOS; i++) {
            resultados.add(pool.submit(() -> {
                salida.await();
                return mockMvc.perform(post("/api/v1/precintos/PR204811950/eventos")
                                .header("X-Usuario", "INS-102").header("X-Rol", "INSPECTOR")
                                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                        .andReturn().getResponse().getStatus();
            }));
        }
        salida.countDown();
        int creados = 0;
        int duplicados = 0;
        for (Future<Integer> f : resultados) {
            int status = f.get();
            if (status == 201) {
                creados++;
            } else if (status == 200) {
                duplicados++;
            }
        }
        pool.shutdown();

        assertEquals(1, creados);
        assertEquals(HILOS - 1, duplicados);
        mockMvc.perform(get("/api/v1/precintos/PR204811950").header("X-Usuario", "U").header("X-Rol", "SUPERVISOR"))
                .andExpect(jsonPath("$.eventos.length()").value(1))
                .andExpect(jsonPath("$.estado").value("INSTALADO"));
    }
}
