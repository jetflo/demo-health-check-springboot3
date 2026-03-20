# Demo Health Check — Spring Boot 3

Projet de démonstration des différentes stratégies de **health check** avec Spring Boot 3 et Spring Actuator.

## Objectif

Montrer comment implémenter des health checks adaptés à différents scénarios rencontrés en production :

| # | Health Check | Description |
|---|---|---|
| 1 | **Classic** | Disk space, mémoire, liveness/readiness (Actuator natif) |
| 2 | **External API with health endpoint** | Appel du `/health` de GitHub API |
| 3 | **External API sans health endpoint** | Vérification du code HTTP d'un endpoint métier |
| 4 | **Kafka** | Connexion à un topic Kafka |
| 5 | **PostgreSQL** | Connexion à la base de données |
| 6 | **Custom métier** | Vérification d'un fichier de configuration obligatoire |
| 7 | **Composite** | Agrégation de checks avec statuts personnalisés |
| 8 | **Circuit Breaker** | État du circuit breaker Resilience4j |

## Stack

- Java 21
- Spring Boot 3.x
- Spring Actuator
- Spring WebFlux (WebClient)
- Spring Kafka
- Spring Data JPA + PostgreSQL
- Resilience4j
- Docker / Docker Compose

## Prérequis

- Java 21+
- Maven 3.9+
- Docker + Docker Compose

## Démarrage rapide

```bash
# Démarrer l'infrastructure (PostgreSQL + Kafka)
docker-compose up -d

# Lancer l'application
./mvnw spring-boot:run
```

## Endpoints Actuator

```bash
# Tous les health checks
curl http://localhost:8080/actuator/health

# Health check détaillé
curl http://localhost:8080/actuator/health | jq

# Liveness probe (pour Kubernetes)
curl http://localhost:8080/actuator/health/liveness

# Readiness probe (pour Kubernetes)
curl http://localhost:8080/actuator/health/readiness
```

## Structure du projet

```
src/main/java/com/demo/healthcheck/
├── DemoHealthCheckApplication.java
├── config/          # Configuration des beans (WebClient, Kafka, etc.)
└── health/          # Implémentation des HealthIndicator
    ├── GithubApiHealthIndicator.java
    ├── ExternalApiHttpCodeHealthIndicator.java
    ├── KafkaTopicHealthIndicator.java
    ├── ConfigFileHealthIndicator.java
    └── ...
```

---

Chaque health check est documenté dans sa propre section ci-dessous.

---

## 1. Classic (Actuator natif)

Spring Boot Actuator fournit nativement plusieurs health checks :
- **diskSpace** : espace disque disponible
- **ping** : simple ping de l'application
- **liveness** / **readiness** : probes pour Kubernetes

Aucun code custom nécessaire, tout est configuré via `application.yml`.

---

## 2. External API with health endpoint (GitHub)

Appelle l'endpoint `https://api.github.com` et vérifie que la réponse est `200 OK`.
Utilise **WebClient** (réactif, non-bloquant).

---

## 3. External API sans health endpoint

Pour les APIs qui n'exposent pas de `/health`, on vérifie simplement qu'un endpoint métier répond avec un code HTTP attendu.
Exemple : `https://httpbin.org/status/200`.

---

## 4. Kafka Topic Health Check

Vérifie que le broker Kafka est joignable et que le topic configuré existe.
L'infrastructure Kafka est fournie via `docker-compose.yml`.

---

## 5. PostgreSQL Health Check

Spring Boot Actuator fournit un `DataSourceHealthIndicator` natif.
PostgreSQL est fourni via `docker-compose.yml`.

---

## 6. Custom Métier — Config File

Exemple de health check purement applicatif : vérifie qu'un fichier de configuration obligatoire est présent sur le filesystem.
Simule un cas réel où l'absence d'un fichier rendrait l'application non fonctionnelle.

---

## 7. Composite Health Check

Regroupe plusieurs health checks sous un même nom avec des règles d'agrégation personnalisées.
Utile pour exposer un check "database" qui agrège la datasource et un check custom.

---

## 8. Circuit Breaker — Resilience4j

Expose l'état du circuit breaker Resilience4j (CLOSED / OPEN / HALF_OPEN) comme health check.
Permet à l'infrastructure (load balancer, Kubernetes) de réagir automatiquement aux dégradations.
