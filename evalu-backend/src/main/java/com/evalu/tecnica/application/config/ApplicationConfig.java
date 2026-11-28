package com.evalu.tecnica.application.config;

import org.springframework.context.annotation.Configuration;

/**
 * Raiz de composicion. Aqui se declaran los beans de los casos de uso (clases del dominio sin
 * anotaciones de Spring) recibiendo sus gateways por constructor. No contiene reglas de negocio.
 *
 * <pre>
 * &#64;Bean
 * public CreateItemUseCase createItemUseCase(ItemRepositoryGateway gateway) {
 *     return new CreateItemUseCase(gateway);
 * }
 * </pre>
 */
@Configuration
public class ApplicationConfig {
}
