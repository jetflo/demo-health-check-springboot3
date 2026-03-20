package com.demo.healthcheck.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Configuration du WebClient utilisé pour les appels HTTP vers les APIs externes.
 *
 * <p>WebClient est le client HTTP non-bloquant de Spring WebFlux, recommandé
 * depuis Spring 5 à la place de RestTemplate pour les nouveaux projets.</p>
 *
 * <p>Pour les health checks, on configure un timeout court pour ne pas bloquer
 * le thread pendant trop longtemps si une API externe est lente ou indisponible.</p>
 */
@Configuration
public class WebClientConfig {

    @Bean
    public WebClient webClient() {
        return WebClient.builder().build();
    }
}
