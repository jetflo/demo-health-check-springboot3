package com.demo.healthcheck.health;

import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

/**
 * Enrichit l'endpoint {@code /actuator/info} avec des informations applicatives custom.
 *
 * <h2>Concept</h2>
 * <p>Spring Actuator expose {@code /actuator/info} pour donner des informations sur
 * l'application (version, environnement, build...). Par défaut il est vide, mais on peut
 * le remplir de deux façons :</p>
 * <ul>
 *   <li><b>Via {@code application.yml}</b> : clés statiques sous {@code info.*}</li>
 *   <li><b>Via un {@code InfoContributor}</b> : données dynamiques calculées au runtime</li>
 * </ul>
 *
 * <h2>Résultat attendu</h2>
 * <pre>{@code
 * GET /actuator/info
 * {
 *   "app": {
 *     "name": "demo-health-check",
 *     "startedAt": "2024-01-15T10:30:00Z"
 *   }
 * }
 * }</pre>
 */
@Component
public class AppInfoContributor implements InfoContributor {

    private final Instant startedAt = Instant.now();

    @Override
    public void contribute(Info.Builder builder) {
        builder.withDetail("app", Map.of(
                "name", "demo-health-check",
                "startedAt", startedAt.toString()
        ));
    }
}
