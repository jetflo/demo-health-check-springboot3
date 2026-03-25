package com.demo.healthcheck.config;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

/**
 * Configuration Kafka : expose un bean {@link AdminClient} pour interagir
 * avec le broker (liste des topics, métadonnées, etc.).
 *
 * <h2>Pourquoi AdminClient ?</h2>
 * <p>{@code AdminClient} est l'API Kafka pour les opérations d'administration :
 * lister les topics, créer/supprimer des topics, décrire les partitions, etc.
 * C'est ce qu'on utilise dans les health checks pour vérifier qu'un topic existe.</p>
 *
 * <h2>Spring Boot et AdminClient</h2>
 * <p>Spring Boot auto-configure un {@link org.springframework.kafka.core.KafkaAdmin}
 * (pour la création de topics via des beans {@code NewTopic}), mais n'expose pas
 * directement un {@code AdminClient} comme bean. On le crée explicitement ici.</p>
 *
 * <p>{@code destroyMethod = "close"} garantit que le client est proprement fermé
 * à l'arrêt du contexte Spring (libération des connexions TCP).</p>
 */
@Configuration
public class KafkaConfig {

    @Bean(destroyMethod = "close")
    public AdminClient kafkaAdminClient(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers) {
        return AdminClient.create(Map.of(
                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers
        ));
    }
}
