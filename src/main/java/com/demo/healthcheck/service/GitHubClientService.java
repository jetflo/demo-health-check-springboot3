package com.demo.healthcheck.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Client GitHub protégé par un Circuit Breaker (Resilience4j).
 *
 * <h2>Health check #8 — Circuit Breaker</h2>
 * <p>Contrairement aux checks précédents, il n'y a <strong>pas de {@code HealthIndicator}
 * à écrire</strong>. Resilience4j s'intègre automatiquement avec Spring Boot Actuator
 * dès que {@code registerHealthIndicator: true} est configuré.</p>
 *
 * <p>Le circuit breaker apparaît dans {@code /actuator/health} avec ses propres statuts :</p>
 * <pre>
 * ┌─────────────────────────────────────────────────────────────────┐
 * │  /actuator/health                                               │
 * │  └── circuitBreakers                                            │
 * │       └── githubClient                                          │
 * │            ├── status: "CIRCUIT_CLOSED"   → UP (normal)        │
 * │            ├── status: "CIRCUIT_OPEN"     → DOWN (en défaut)   │
 * │            └── status: "CIRCUIT_HALF_OPEN"→ UNKNOWN (test)     │
 * └─────────────────────────────────────────────────────────────────┘
 * </pre>
 *
 * <h2>Fonctionnement du Circuit Breaker</h2>
 * <pre>
 *                    failures >= threshold
 *   CLOSED ──────────────────────────────────► OPEN
 *     ▲                                          │
 *     │                        waitDuration      │
 *     │              ◄───────────────────────────┘
 *     │           HALF_OPEN
 *     │         (test calls)
 *     └──────────────────── success
 * </pre>
 *
 * <h2>@Retry + @CircuitBreaker</h2>
 * <p>Les deux annotations sont cumulables. L'ordre d'application est important :
 * {@code Retry(CircuitBreaker(function))} — le retry s'applique d'abord,
 * puis les échecs sont comptabilisés par le circuit breaker.</p>
 *
 * <h2>Fallback</h2>
 * <p>La méthode fallback est appelée quand le circuit est OPEN ou quand toutes les
 * tentatives ont échoué. Elle doit avoir la même signature + un paramètre {@code Exception}.</p>
 *
 * <h2>Pour simuler un OPEN en démo</h2>
 * <pre>{@code
 * # Couper le réseau ou pointer vers une URL invalide dans application.yml :
 * app.health.github-api.zen-url: https://invalid.github.example.com/zen
 * # Appeler plusieurs fois GET /zen jusqu'à atteindre failureRateThreshold
 * }</pre>
 */
@Service
public class GitHubClientService {

    private static final Logger log = LoggerFactory.getLogger(GitHubClientService.class);

    private final RestClient restClient;
    private final String zenUrl;

    public GitHubClientService(
            RestClient restClient,
            @Value("${app.health.github-api.zen-url}") String zenUrl) {
        this.restClient = restClient;
        this.zenUrl = zenUrl;
    }

    /**
     * Appelle l'endpoint GitHub Zen (citation aléatoire) protégé par Circuit Breaker + Retry.
     *
     * <p>{@code /zen} est un endpoint GitHub qui retourne une phrase d'inspiration.
     * Il n'a pas de valeur métier — il sert ici à illustrer un appel à une API externe
     * avec protection Resilience4j.</p>
     *
     * @return la citation GitHub Zen, ou le message de fallback si le circuit est ouvert
     */
    @CircuitBreaker(name = "githubClient", fallbackMethod = "getZenFallback")
    @Retry(name = "githubClient")
    public String getZen() {
        log.debug("Calling GitHub Zen API: {}", zenUrl);
        return restClient.get()
                .uri(zenUrl)
                .retrieve()
                .body(String.class);
    }

    /**
     * Fallback appelé quand le circuit est OPEN ou après épuisement des retries.
     * Même signature que {@link #getZen()} + paramètre {@code Exception}.
     */
    private String getZenFallback(Exception e) {
        log.warn("GitHub Zen API unavailable, using fallback. Reason: {}", e.getMessage());
        return "GitHub is currently unavailable — circuit breaker is OPEN";
    }
}
