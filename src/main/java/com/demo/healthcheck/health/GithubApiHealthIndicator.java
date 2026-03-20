package com.demo.healthcheck.health;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Health check #2 — API externe avec endpoint de santé dédié.
 *
 * <h2>Scénario</h2>
 * <p>L'API cible (ici GitHub) expose elle-même un endpoint de santé.
 * On l'appelle directement et on interprète la réponse HTTP :</p>
 * <ul>
 *   <li>{@code 2xx} → {@code UP}</li>
 *   <li>Toute autre réponse ou timeout → {@code DOWN}</li>
 * </ul>
 *
 * <h2>RestClient et les codes HTTP non-2xx</h2>
 * <p>Par défaut, {@code RestClient} lève une exception sur les codes 4xx/5xx.
 * On utilise {@code .exchange()} pour accéder au code brut sans exception,
 * quelle que soit la réponse.</p>
 *
 * <h2>Résultat attendu</h2>
 * <pre>{@code
 * GET /actuator/health/githubApi
 * {
 *   "status": "UP",
 *   "details": {
 *     "url": "https://api.github.com",
 *     "httpStatus": 200
 *   }
 * }
 * }</pre>
 *
 * <h2>Nommage automatique</h2>
 * <p>Spring dérive le nom du check depuis le nom du bean :
 * {@code GithubApiHealthIndicator} → clé {@code githubApi} dans {@code /actuator/health}.</p>
 */
@Component
public class GithubApiHealthIndicator implements HealthIndicator {

    private final RestClient restClient;
    private final String githubUrl;

    public GithubApiHealthIndicator(
            RestClient restClient,
            @Value("${app.health.github-api.url}") String githubUrl) {
        this.restClient = restClient;
        this.githubUrl = githubUrl;
    }

    @Override
    public Health health() {
        try {
            // .exchange() donne accès à la réponse brute (sans exception sur 4xx/5xx)
            int statusCode = restClient.get()
                    .uri(githubUrl)
                    .exchange((request, response) -> response.getStatusCode().value());

            if (statusCode >= 200 && statusCode < 300) {
                return Health.up()
                        .withDetail("url", githubUrl)
                        .withDetail("httpStatus", statusCode)
                        .build();
            }

            return Health.down()
                    .withDetail("url", githubUrl)
                    .withDetail("httpStatus", statusCode)
                    .withDetail("reason", "Unexpected HTTP status")
                    .build();

        } catch (Exception e) {
            return Health.down()
                    .withDetail("url", githubUrl)
                    .withDetail("reason", e.getMessage())
                    .build();
        }
    }
}
