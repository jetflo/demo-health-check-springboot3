package com.demo.healthcheck.health;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

/**
 * Health check #3 — API externe SANS endpoint de santé dédié.
 *
 * <h2>Scénario</h2>
 * <p>L'API cible ne fournit pas de {@code /health} ou {@code /status}.
 * On appelle un endpoint fonctionnel réel et on vérifie que le code HTTP
 * retourné fait partie des codes "acceptables" configurés.</p>
 *
 * <h2>Différence avec le check #2</h2>
 * <ul>
 *   <li><strong>#2 (GitHub)</strong> : endpoint de santé dédié, on attend du {@code 2xx}.</li>
 *   <li><strong>#3 (httpbin)</strong> : endpoint métier, les codes acceptables sont
 *       configurables — par exemple {@code 200, 204, 404} si un 404 signifie
 *       "ressource absente mais serveur opérationnel".</li>
 * </ul>
 *
 * <h2>Anti-patterns à éviter</h2>
 * <ul>
 *   <li>Ne pas appeler un endpoint qui écrit en base (effets de bord).</li>
 *   <li>Ne pas ignorer le timeout : une API lente dégrade tous les checks.</li>
 *   <li>Ne pas considérer un {@code 500} comme "UP" même si le serveur répond.</li>
 * </ul>
 *
 * <h2>Résultat attendu</h2>
 * <pre>{@code
 * GET /actuator/health/externalApiHttp
 * {
 *   "status": "UP",
 *   "details": {
 *     "url": "https://httpbin.org/status/200",
 *     "httpStatus": 200,
 *     "acceptableStatuses": [200, 204]
 *   }
 * }
 * }</pre>
 */
@Component
public class ExternalApiHttpHealthIndicator implements HealthIndicator {

    /**
     * Codes HTTP considérés comme "l'API est opérationnelle".
     * Configurables pour s'adapter à chaque API.
     */
    private static final List<Integer> ACCEPTABLE_STATUSES = List.of(200, 204);

    private final RestClient restClient;
    private final String externalApiUrl;

    public ExternalApiHttpHealthIndicator(
            RestClient restClient,
            @Value("${app.health.external-api.url}") String externalApiUrl) {
        this.restClient = restClient;
        this.externalApiUrl = externalApiUrl;
    }

    @Override
    public Health health() {
        try {
            // .exchange() : accès au code HTTP brut, sans exception sur 4xx/5xx
            int statusCode = restClient.get()
                    .uri(externalApiUrl)
                    .exchange((request, response) -> response.getStatusCode().value());

            if (ACCEPTABLE_STATUSES.contains(statusCode)) {
                return Health.up()
                        .withDetail("url", externalApiUrl)
                        .withDetail("httpStatus", statusCode)
                        .withDetail("acceptableStatuses", ACCEPTABLE_STATUSES)
                        .build();
            }

            return Health.down()
                    .withDetail("url", externalApiUrl)
                    .withDetail("httpStatus", statusCode)
                    .withDetail("acceptableStatuses", ACCEPTABLE_STATUSES)
                    .withDetail("reason", "HTTP status not in acceptable list")
                    .build();

        } catch (Exception e) {
            return Health.down()
                    .withDetail("url", externalApiUrl)
                    .withDetail("acceptableStatuses", ACCEPTABLE_STATUSES)
                    .withDetail("reason", e.getMessage())
                    .build();
        }
    }
}
