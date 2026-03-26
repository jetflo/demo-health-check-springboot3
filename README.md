# Demo Health Check — Spring Boot 3

Projet de démonstration des différentes stratégies de **health check** avec Spring Boot 3 et Spring Actuator.

## Objectif

Montrer comment implémenter des health checks adaptés à différents scénarios rencontrés en production :

| #  | Health Check | Classe | Description |
|----|---|---|---|
| 1  | **Classic** | *(natif Actuator)* | Disk space, ping, liveness/readiness |
| 2  | **External API — health endpoint** | `GithubApiHealthIndicator` | Appel du `/` de GitHub API |
| 3  | **External API — code HTTP** | `ExternalApiHttpHealthIndicator` | Vérification du code HTTP d'un endpoint métier |
| 4  | **Kafka topic** | `KafkaTopicHealthIndicator` | Existence du topic dans le broker |
| 5  | **PostgreSQL** | `DatabaseHealthIndicator` | Présence d'une donnée métier critique en base |
| 6  | **Fichier de config** | `ConfigFileHealthIndicator` | Fichier obligatoire présent et lisible |
| 7  | **Composite + groupes** | `JvmHealthContributor` | Heap JVM + threads, groupes liveness/readiness/external |
| 8  | **Circuit Breaker** | *(natif Resilience4j)* | État CLOSED/OPEN/HALF_OPEN dans Actuator |
| 9  | **API SOAP** | `SoapApiHealthIndicator` | Check par code retour dans le corps XML |

---

## Cours : HealthIndicator en Spring Boot

### Les interfaces clés

Spring Boot Actuator repose sur deux interfaces pour implémenter des health checks custom :

```
HealthIndicator                   → check simple (une seule valeur UP/DOWN)
CompositeHealthContributor        → check agrégé (plusieurs sous-checks)
```

#### HealthIndicator

L'interface à implémenter pour créer un check custom :

```java
@Component
public class MonHealthIndicator implements HealthIndicator {

    @Override
    public Health health() {
        // votre logique ici
        if (toutVaBien()) {
            return Health.up()
                    .withDetail("clé", "valeur")
                    .build();
        }
        return Health.down()
                .withDetail("reason", "message d'erreur")
                .build();
    }
}
```

**Nommage automatique** : Spring dérive la clé Actuator depuis le nom du bean.
`GithubApiHealthIndicator` → supprime le suffixe `HealthIndicator` → clé **`githubApi`**

#### CompositeHealthContributor

Pour grouper plusieurs sous-checks sous une même clé parent :

```java
@Component("jvm")
public class JvmHealthContributor implements CompositeHealthContributor {

    private final Map<String, HealthContributor> contributors = Map.of(
        "heap",    (HealthIndicator) this::checkHeap,
        "threads", (HealthIndicator) this::checkThreads
    );

    @Override
    public HealthContributor getContributor(String name) {
        return contributors.get(name);
    }

    @Override
    public Iterator<NamedContributor<HealthContributor>> iterator() {
        return NamedContributor.iterator(contributors);
    }
}
```

Le statut parent est **calculé automatiquement** : si un sous-check est `DOWN`, le parent passe `DOWN`.

### Les statuts disponibles

| Statut | Signification | Utilisation |
|---|---|---|
| `UP` | Tout va bien | Nominal |
| `DOWN` | Problème détecté | Dépendance indisponible |
| `OUT_OF_SERVICE` | Volontairement hors service | Maintenance |
| `UNKNOWN` | Impossible de déterminer | État intermédiaire (ex: HALF_OPEN) |

### Cycle de vie d'un health check dans Actuator

```
GET /actuator/health
        │
        ▼
HealthEndpoint (Actuator)
        │
        ├── Collecte tous les beans HealthIndicator
        ├── Collecte tous les CompositeHealthContributor
        ├── Appelle chaque .health()
        ├── Agrège les statuts (le pire statut remonte)
        └── Retourne le résultat JSON
```

La priorité des statuts (du plus grave au moins grave) :
```
DOWN > OUT_OF_SERVICE > UNKNOWN > UP
```

### Groupes Actuator (probes Kubernetes)

Les groupes permettent d'exposer des endpoints dédiés pour les probes K8s :

```yaml
management:
  endpoint:
    health:
      group:
        liveness:   # GET /actuator/health/liveness
          include: livenessState, diskSpace, ping, jvm
        readiness:  # GET /actuator/health/readiness
          include: readinessState, db, kafka
        external:   # GET /actuator/health/external
          include: githubApi, externalApiHttp
```

```
livenessProbe  → /actuator/health/liveness   (l'app est-elle vivante ?)
readinessProbe → /actuator/health/readiness  (l'app est-elle prête ?)
```

Un seul check `DOWN` dans un groupe suffit à faire passer le groupe `DOWN`.

### Bonnes pratiques

**Timeout obligatoire** — un health check ne doit jamais bloquer indéfiniment :
```java
// RestClient : configurer SimpleClientHttpRequestFactory avec setReadTimeout()
// AdminClient Kafka : .get(3, TimeUnit.SECONDS)
// SOAP/XML : le timeout du RestClient s'applique
```

**Ne pas avoir d'effets de bord** — ne jamais appeler un endpoint qui écrit en base,
envoie un email ou modifie un état. Le health check doit être idempotent et en lecture seule.

**Granularité** — préférer plusieurs checks spécialisés plutôt qu'un seul check monolithique.
En cas de DOWN, il est plus facile de diagnostiquer si chaque dépendance a son propre check.

**Sécurité XML** — lors du parsing de réponses XML (SOAP), toujours désactiver les entités
externes (XXE) via `DocumentBuilderFactory` :
```java
factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
```

---

## Stack

- Java 21
- Spring Boot 3.4
- Spring Actuator
- Spring Web (`RestClient` — HTTP synchrone, sans WebFlux)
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
curl http://localhost:8080/actuator/health | jq

# Par check individuel
curl http://localhost:8080/actuator/health/githubApi
curl http://localhost:8080/actuator/health/kafkaTopic
curl http://localhost:8080/actuator/health/database
curl http://localhost:8080/actuator/health/configFile
curl http://localhost:8080/actuator/health/soapApi
curl http://localhost:8080/actuator/health/jvm

# Groupes (probes Kubernetes)
curl http://localhost:8080/actuator/health/liveness
curl http://localhost:8080/actuator/health/readiness
curl http://localhost:8080/actuator/health/external
```

## Simuler un DOWN

```bash
# ConfigFile : supprimer le fichier
rm /tmp/demo-health-check/required-config.properties
# → remettre : mkdir -p /tmp/demo-health-check && echo "x=y" > /tmp/demo-health-check/required-config.properties

# SOAP : modifier SoapMockController pour retourner code "99" au lieu de "01"

# Circuit Breaker : pointer zen-url vers une URL invalide dans application.yml
# puis appeler plusieurs fois jusqu'à atteindre failureRateThreshold
```

## Structure du projet

```
src/main/java/com/demo/healthcheck/
├── DemoHealthCheckApplication.java
├── config/
│   ├── RestClientConfig.java       # RestClient avec timeout (remplace WebClient/WebFlux)
│   └── KafkaConfig.java            # AdminClient Kafka
├── domain/
│   └── AppMetadata.java            # Entité JPA (table app_metadata)
├── health/
│   ├── AppInfoContributor.java          # /actuator/info
│   ├── GithubApiHealthIndicator.java    # HC#2 - API externe avec /health
│   ├── ExternalApiHttpHealthIndicator.java # HC#3 - API externe sans /health
│   ├── KafkaTopicHealthIndicator.java   # HC#4 - Topic Kafka
│   ├── DatabaseHealthIndicator.java     # HC#5 - PostgreSQL donnée métier
│   ├── ConfigFileHealthIndicator.java   # HC#6 - Fichier de config
│   ├── JvmHealthContributor.java        # HC#7 - Composite (heap + threads)
│   └── SoapApiHealthIndicator.java      # HC#9 - API SOAP
├── mock/
│   └── SoapMockController.java     # Mock SOAP embarqué (démo uniquement)
└── service/
    └── GitHubClientService.java    # HC#8 - Circuit Breaker Resilience4j
```
