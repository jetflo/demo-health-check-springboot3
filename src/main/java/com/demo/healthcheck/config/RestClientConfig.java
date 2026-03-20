package com.demo.healthcheck.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * Configuration du {@link RestClient} utilisé pour les appels HTTP vers les APIs externes.
 *
 * <h2>RestClient vs RestTemplate vs WebClient</h2>
 * <ul>
 *   <li>{@code RestTemplate} — historique, synchrone, déprécié pour les nouveaux projets.</li>
 *   <li>{@code WebClient} — non-bloquant, réactif (Spring WebFlux). Puissant mais complexe
 *       si on n'a pas besoin de réactif.</li>
 *   <li>{@code RestClient} (Spring 6.1 / Boot 3.2+) — <strong>synchrone, fluent,
 *       sans WebFlux</strong>. C'est le choix recommandé pour un projet MVC classique.</li>
 * </ul>
 *
 * <h2>Timeout</h2>
 * <p>Le timeout est configuré via {@link SimpleClientHttpRequestFactory}, inclus dans
 * {@code spring-web} (pas de dépendance supplémentaire).</p>
 */
@Configuration
public class RestClientConfig {

    /**
     * Timeout de connexion : durée max pour établir la connexion TCP.
     */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);

    /**
     * Timeout de lecture : durée max pour recevoir la première réponse
     * une fois la connexion établie.
     */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

    @Bean
    public RestClient restClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT);
        factory.setReadTimeout(READ_TIMEOUT);

        return RestClient.builder()
                .requestFactory(factory)
                .build();
    }
}
