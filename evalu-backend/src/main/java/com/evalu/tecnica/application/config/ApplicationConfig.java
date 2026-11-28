package com.evalu.tecnica.application.config;

import com.evalu.tecnica.domain.gateway.EventoCustodiaRepositoryGateway;
import com.evalu.tecnica.domain.gateway.PrecintoRepositoryGateway;
import com.evalu.tecnica.domain.usecase.custodia.GetPrecintoUseCase;
import com.evalu.tecnica.domain.usecase.custodia.RegisterEventoCustodiaUseCase;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Raiz de composicion. Aqui se declaran los beans de los casos de uso (clases del dominio sin
 * anotaciones de Spring) recibiendo sus gateways por constructor. No contiene reglas de negocio.
 */
@Configuration
public class ApplicationConfig {

    /** Reloj del servidor; se inyecta para poder reproducir {@code llega_en} en las pruebas. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public RegisterEventoCustodiaUseCase registerEventoCustodiaUseCase(EventoCustodiaRepositoryGateway gateway,
            Clock clock) {
        return new RegisterEventoCustodiaUseCase(gateway, clock);
    }

    @Bean
    public GetPrecintoUseCase getPrecintoUseCase(PrecintoRepositoryGateway precintos,
            EventoCustodiaRepositoryGateway eventos) {
        return new GetPrecintoUseCase(precintos, eventos);
    }
}
