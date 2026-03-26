package com.demo.healthcheck.health;

import org.springframework.boot.actuate.health.CompositeHealthContributor;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthContributor;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.actuate.health.NamedContributor;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.ThreadMXBean;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Health check #7 — Composite : JVM (heap + threads).
 *
 * <h2>CompositeHealthContributor</h2>
 * <p>Un {@link CompositeHealthContributor} regroupe plusieurs {@link HealthIndicator}
 * sous une même clé parent. Dans {@code /actuator/health}, cela produit une hiérarchie :</p>
 * <pre>{@code
 * {
 *   "jvm": {
 *     "status": "UP",
 *     "components": {
 *       "heap":    { "status": "UP",   "details": { ... } },
 *       "threads": { "status": "UP",   "details": { ... } }
 *     }
 *   }
 * }
 * }</pre>
 *
 * <p>Le statut parent ({@code jvm}) est automatiquement calculé par Spring :
 * si l'un des composants est {@code DOWN}, le parent passe {@code DOWN}.</p>
 *
 * <h2>Quand utiliser un Composite ?</h2>
 * <ul>
 *   <li>Regrouper des checks liés (ex : plusieurs datasources, plusieurs topics Kafka).</li>
 *   <li>Éviter de polluer le niveau racine avec trop de clés.</li>
 *   <li>Donner une vue agrégée avec le détail disponible en dessous.</li>
 * </ul>
 *
 * <h2>Nommage</h2>
 * <p>Le nom du bean ({@code @Component("jvm")}) devient la clé dans Actuator.
 * Sans paramètre, Spring dériverait {@code jvmHealthContributor} — le suffixe
 * {@code HealthContributor} est retiré automatiquement, ce qui donnerait {@code jvm} quand même,
 * mais le nommage explicite est plus lisible.</p>
 *
 * <h2>Pour déclencher un DOWN</h2>
 * <p>Réduire les seuils dans le code (ex : {@code HEAP_WARN_THRESHOLD = 0.01})
 * pour simuler une alerte en démo.</p>
 */
@Component("jvm")
public class JvmHealthContributor implements CompositeHealthContributor {

    /** Seuil d'alerte : heap utilisée > 85% → DOWN. */
    private static final double HEAP_WARN_THRESHOLD = 0.85;

    /** Seuil d'alerte : plus de 500 threads actifs → DOWN. */
    private static final int THREAD_WARN_THRESHOLD = 500;

    private final Map<String, HealthContributor> contributors;

    public JvmHealthContributor() {
        // LinkedHashMap pour garantir l'ordre d'affichage dans l'output JSON
        this.contributors = new LinkedHashMap<>();
        this.contributors.put("heap", (HealthIndicator) this::checkHeap);
        this.contributors.put("threads", (HealthIndicator) this::checkThreads);
    }

    @Override
    public HealthContributor getContributor(String name) {
        return contributors.get(name);
    }

    @Override
    public Iterator<NamedContributor<HealthContributor>> iterator() {
        return contributors.entrySet().stream()
                .map(entry -> NamedContributor.of(entry.getKey(), entry.getValue()))
                .iterator();
    }

    // ─────────────────────────────────────────────
    // Sous-checks
    // ─────────────────────────────────────────────

    /**
     * Vérifie que la heap JVM n'est pas saturée.
     * Source : {@link MemoryMXBean} — aucune dépendance externe.
     */
    private Health checkHeap() {
        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        long used = memoryMXBean.getHeapMemoryUsage().getUsed();
        long max  = memoryMXBean.getHeapMemoryUsage().getMax();

        double usedPercent = max > 0 ? (double) used / max : 0;
        long usedMb  = used / (1024 * 1024);
        long maxMb   = max  / (1024 * 1024);

        Health.Builder builder = usedPercent > HEAP_WARN_THRESHOLD
                ? Health.down().withDetail("reason", "Heap usage exceeds threshold")
                : Health.up();

        return builder
                .withDetail("usedMb", usedMb)
                .withDetail("maxMb", maxMb)
                .withDetail("usedPercent", String.format("%.1f%%", usedPercent * 100))
                .withDetail("threshold", String.format("%.0f%%", HEAP_WARN_THRESHOLD * 100))
                .build();
    }

    /**
     * Vérifie que le nombre de threads actifs reste raisonnable.
     * Un nombre excessif peut indiquer un thread leak.
     * Source : {@link ThreadMXBean}.
     */
    private Health checkThreads() {
        ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
        int threadCount = threadMXBean.getThreadCount();

        Health.Builder builder = threadCount > THREAD_WARN_THRESHOLD
                ? Health.down().withDetail("reason", "Thread count exceeds threshold")
                : Health.up();

        return builder
                .withDetail("count", threadCount)
                .withDetail("threshold", THREAD_WARN_THRESHOLD)
                .build();
    }
}
