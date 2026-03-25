package com.demo.healthcheck.health;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Health check #5 — PostgreSQL : vérification d'une donnée métier critique.
 *
 * <h2>Scénario</h2>
 * <p>Spring Boot Actuator auto-configure un check {@code db} (clé {@code db}) qui
 * vérifie la <strong>connectivité</strong> à la base via une requête de validation
 * ({@code SELECT 1} ou équivalent). C'est insuffisant en production.</p>
 *
 * <p>Ce check custom vérifie que des <strong>données critiques</strong> sont présentes :
 * ici, la ligne {@code version} dans {@code app_metadata}, insérée par le script
 * d'initialisation. Si la table est vide ou corrompue, l'application ne peut pas
 * fonctionner correctement même si la connexion est établie.</p>
 *
 * <h2>Différence avec le check natif</h2>
 * <pre>
 * ┌──────────────────────────────────────────────────────┐
 * │  /actuator/health                                    │
 * │  ├── db         (natif)  → connexion + requête SQL   │
 * │  └── database   (custom) → donnée métier présente ?  │
 * └──────────────────────────────────────────────────────┘
 * </pre>
 *
 * <h2>Pourquoi JdbcTemplate plutôt qu'un Repository ?</h2>
 * <p>Un {@link org.springframework.data.jpa.repository.JpaRepository} crée un contexte
 * de persistance complet (transactions, proxy JPA, etc.) — trop lourd pour un health check.
 * {@link JdbcTemplate} exécute une requête SQL directe, sans overhead JPA.</p>
 *
 * <h2>Résultat attendu</h2>
 * <pre>{@code
 * GET /actuator/health/database
 * {
 *   "status": "UP",
 *   "details": {
 *     "table": "app_metadata",
 *     "checkedKey": "version",
 *     "value": "0.0.1-SNAPSHOT"
 *   }
 * }
 * }</pre>
 */
@Component
public class DatabaseHealthIndicator implements HealthIndicator {

    private static final String CHECKED_KEY = "version";
    private static final String QUERY = "SELECT value FROM app_metadata WHERE key = ?";

    private final JdbcTemplate jdbcTemplate;

    public DatabaseHealthIndicator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Health health() {
        try {
            List<String> results = jdbcTemplate.queryForList(QUERY, String.class, CHECKED_KEY);

            if (results.isEmpty()) {
                return Health.down()
                        .withDetail("table", "app_metadata")
                        .withDetail("checkedKey", CHECKED_KEY)
                        .withDetail("reason", "Mandatory configuration key not found")
                        .build();
            }

            return Health.up()
                    .withDetail("table", "app_metadata")
                    .withDetail("checkedKey", CHECKED_KEY)
                    .withDetail("value", results.get(0))
                    .build();

        } catch (Exception e) {
            return Health.down()
                    .withDetail("table", "app_metadata")
                    .withDetail("checkedKey", CHECKED_KEY)
                    .withDetail("reason", e.getMessage())
                    .build();
        }
    }
}
