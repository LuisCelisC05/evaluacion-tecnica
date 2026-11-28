package com.evalu.tecnica.infrastructure.entrypoints.rest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evalu.tecnica.domain.usecase.DomainException;
import com.evalu.tecnica.infrastructure.entrypoints.rest.handler.GlobalExceptionHandler;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Plantilla de prueba de entrypoint: MockMvc standalone, sin contexto Spring. */
@ExtendWith(OutputCaptureExtension.class)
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
    void validationFailureReturns422WithFieldAndMessage() throws Exception {
        mockMvc.perform(post("/test/validate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cedulaConductor\":\"abc\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.errors[0]").value("cedula_conductor: solo digitos"));
    }

    @Test
    void validationFailureDoesNotLogRejectedValue(CapturedOutput output) throws Exception {
        mockMvc.perform(post("/test/validate").contentType(MediaType.APPLICATION_JSON)
                .content("{\"cedulaConductor\":\"1094482317x\"}"));
        assertFalse(output.getAll().contains("1094482317"));
    }

    @Test
    void unexpectedExceptionReturnsInternalServerError() throws Exception {
        mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errors[0]").value("Ha ocurrido un error inesperado"));
    }

    record Body(@Pattern(regexp = "[0-9]+", message = "solo digitos") String cedulaConductor) {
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

        @PostMapping("/test/validate")
        String validate(@Valid @RequestBody Body body) {
            return "ok";
        }
    }
}
