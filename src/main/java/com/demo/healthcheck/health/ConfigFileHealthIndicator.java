package com.demo.healthcheck.health;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.io.File;
import java.time.Instant;

/**
 * Health check #6 — Fichier de configuration obligatoire.
 *
 * <h2>Scénario</h2>
 * <p>Certaines applications dépendent de fichiers externes montés au runtime :
 * certificats TLS, fichiers de secrets, configurations injectées par un orchestrateur
 * (Kubernetes ConfigMap/Secret en volume, Docker bind mount, etc.).</p>
 *
 * <p>Si ce fichier est absent ou illisible au démarrage ou en cours d'exécution,
 * l'application ne peut pas fonctionner correctement. Ce check le détecte avant
 * qu'une vraie erreur métier ne survienne.</p>
 *
 * <h2>Ce qu'on vérifie</h2>
 * <ol>
 *   <li>Le fichier <strong>existe</strong> au chemin configuré.</li>
 *   <li>Il s'agit bien d'un <strong>fichier</strong> (pas d'un répertoire).</li>
 *   <li>L'application peut le <strong>lire</strong>.</li>
 *   <li>Il n'est pas <strong>vide</strong> (taille > 0).</li>
 * </ol>
 *
 * <h2>Cas d'usage réels</h2>
 * <ul>
 *   <li>Keystore / truststore montés en volume Kubernetes.</li>
 *   <li>Fichier {@code .env} ou {@code secrets.properties} injecté par Vault.</li>
 *   <li>Fichier de configuration partagé entre plusieurs services.</li>
 * </ul>
 *
 * <h2>Pour tester</h2>
 * <pre>{@code
 * # UP : créer le fichier
 * mkdir -p /tmp/demo-health-check
 * echo "app.secret=demo" > /tmp/demo-health-check/required-config.properties
 *
 * # DOWN : supprimer le fichier
 * rm /tmp/demo-health-check/required-config.properties
 * }</pre>
 *
 * <h2>Résultat attendu (UP)</h2>
 * <pre>{@code
 * GET /actuator/health/configFile
 * {
 *   "status": "UP",
 *   "details": {
 *     "path": "/tmp/demo-health-check/required-config.properties",
 *     "sizeBytes": 18,
 *     "lastModified": "2024-01-15T10:30:00Z"
 *   }
 * }
 * }</pre>
 */
@Component
public class ConfigFileHealthIndicator implements HealthIndicator {

    private final String filePath;

    public ConfigFileHealthIndicator(
            @Value("${app.health.config-file.path}") String filePath) {
        this.filePath = filePath;
    }

    @Override
    public Health health() {
        File file = new File(filePath);

        if (!file.exists()) {
            return Health.down()
                    .withDetail("path", filePath)
                    .withDetail("reason", "File does not exist")
                    .build();
        }

        if (!file.isFile()) {
            return Health.down()
                    .withDetail("path", filePath)
                    .withDetail("reason", "Path exists but is not a file")
                    .build();
        }

        if (!file.canRead()) {
            return Health.down()
                    .withDetail("path", filePath)
                    .withDetail("reason", "File is not readable")
                    .build();
        }

        if (file.length() == 0) {
            return Health.down()
                    .withDetail("path", filePath)
                    .withDetail("reason", "File is empty")
                    .build();
        }

        return Health.up()
                .withDetail("path", filePath)
                .withDetail("sizeBytes", file.length())
                .withDetail("lastModified", Instant.ofEpochMilli(file.lastModified()).toString())
                .build();
    }
}
