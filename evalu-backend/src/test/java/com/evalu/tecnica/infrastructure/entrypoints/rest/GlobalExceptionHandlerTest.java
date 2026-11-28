package com.evalu.tecnica.infrastructure.entrypoints.rest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evalu.tecnica.domain.usecase.DomainException;
import com.evalu.tecnica.infrastructure.entrypoints.rest.handler.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Plantilla de prueba de entrypoint: MockMvc standalone, sin contexto Spring. */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void domainExceptionReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/test/domain"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("regla violada"));
    }

    @Test
    void unexpectedExceptionReturnsInternalServerError() throws Exception {
        mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errors[0]").value("Ha ocurrido un error inesperado"));
    }

    @RestController
    static class ThrowingController {

        @GetMapping("/test/domain")
        String domain() {
            throw new DomainException("regla violada");
        }

        @GetMapping("/test/boom")
        String boom() {
            throw new IllegalStateException("detalle interno");
        }
    }
}
