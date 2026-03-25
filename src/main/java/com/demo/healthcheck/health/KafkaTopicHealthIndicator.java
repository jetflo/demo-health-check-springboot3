package com.demo.healthcheck.health;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.TopicDescription;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Health check #4 — Topic Kafka.
 *
 * <h2>Scénario</h2>
 * <p>On vérifie qu'un topic Kafka spécifique existe et est accessible,
 * en remontant le nombre de partitions comme information de diagnostic.</p>
 *
 * <h2>Différence avec le check natif Actuator</h2>
 * <p>Spring Boot Actuator inclut un {@code KafkaHealthIndicator} natif (clé {@code kafka}).
 * Il vérifie uniquement la <strong>connectivité au broker</strong>.</p>
 * <p>Ce check custom (clé {@code kafkaTopic}) va plus loin : il vérifie que le
 * <strong>topic que l'application consomme/produit existe réellement</strong>.
 * Un broker peut être UP alors qu'un topic a été supprimé accidentellement.</p>
 *
 * <pre>
 * ┌─────────────────────────────────────┐
 * │  /actuator/health                   │
 * │  ├── kafka        (natif)  → broker │
 * │  └── kafkaTopic   (custom) → topic  │
 * └─────────────────────────────────────┘
 * </pre>
 *
 * <h2>AdminClient et timeout</h2>
 * <p>Les opérations {@code AdminClient} sont asynchrones (retournent des {@code KafkaFuture}).
 * On utilise {@code .get(timeout, TimeUnit)} pour les rendre synchrones avec un timeout,
 * indispensable pour ne pas bloquer indéfiniment si le broker est lent.</p>
 *
 * <h2>Résultat attendu</h2>
 * <pre>{@code
 * GET /actuator/health/kafkaTopic
 * {
 *   "status": "UP",
 *   "details": {
 *     "topic": "demo-health-topic",
 *     "partitions": 1
 *   }
 * }
 * }</pre>
 */
@Component
public class KafkaTopicHealthIndicator implements HealthIndicator {

    private static final long TIMEOUT_SECONDS = 3;

    private final AdminClient adminClient;
    private final String topicName;

    public KafkaTopicHealthIndicator(
            AdminClient adminClient,
            @Value("${app.health.kafka.topic}") String topicName) {
        this.adminClient = adminClient;
        this.topicName = topicName;
    }

    @Override
    public Health health() {
        try {
            // Étape 1 : vérifier que le topic existe dans la liste
            Set<String> topics = adminClient.listTopics()
                    .names()
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

            if (!topics.contains(topicName)) {
                return Health.down()
                        .withDetail("topic", topicName)
                        .withDetail("reason", "Topic not found")
                        .withDetail("availableTopics", topics)
                        .build();
            }

            // Étape 2 : récupérer les métadonnées du topic (partitions)
            Map<String, TopicDescription> descriptions = adminClient
                    .describeTopics(Set.of(topicName))
                    .allTopicNames()
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

            int partitionCount = descriptions.get(topicName).partitions().size();

            return Health.up()
                    .withDetail("topic", topicName)
                    .withDetail("partitions", partitionCount)
                    .build();

        } catch (Exception e) {
            return Health.down()
                    .withDetail("topic", topicName)
                    .withDetail("reason", e.getMessage())
                    .build();
        }
    }
}
