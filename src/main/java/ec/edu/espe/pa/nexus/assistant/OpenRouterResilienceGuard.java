package ec.edu.espe.pa.nexus.assistant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class OpenRouterResilienceGuard {
    private static final Logger log = LoggerFactory.getLogger(OpenRouterResilienceGuard.class);

    private final Semaphore bulkhead;
    private final int failureThreshold;
    private final long openDurationMs;
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicLong openUntilEpochMs = new AtomicLong(0);

    public OpenRouterResilienceGuard(
            @Value("${openrouter.bulkhead.max-concurrent-calls:25}") int maxConcurrentCalls,
            @Value("${openrouter.circuit-breaker.failure-threshold:5}") int failureThreshold,
            @Value("${openrouter.circuit-breaker.open-duration-ms:30000}") long openDurationMs) {
        this.bulkhead = new Semaphore(Math.max(1, maxConcurrentCalls));
        this.failureThreshold = Math.max(1, failureThreshold);
        this.openDurationMs = Math.max(1_000, openDurationMs);
    }

    public <T> Mono<T> protect(Mono<T> call) {
        return Mono.defer(() -> {
            long now = System.currentTimeMillis();
            if (now < openUntilEpochMs.get()) {
                return Mono.error(new OpenRouterPermanentException(
                        "El circuito de protección de OpenRouter está abierto temporalmente por fallos consecutivos"));
            }
            if (!bulkhead.tryAcquire()) {
                return Mono.error(new OpenRouterTransientException(
                        "Límite de concurrencia de OpenRouter alcanzado; intenta nuevamente en unos segundos"));
            }
            return call
                    .doOnSuccess(ignored -> onSuccess())
                    .doOnError(this::onError)
                    .doFinally(ignored -> bulkhead.release());
        });
    }

    public void reset() {
        consecutiveFailures.set(0);
        openUntilEpochMs.set(0);
    }

    private void onSuccess() {
        consecutiveFailures.set(0);
        openUntilEpochMs.set(0);
    }

    private void onError(Throwable error) {
        if (error instanceof OpenRouterTransientException) {
            int failures = consecutiveFailures.incrementAndGet();
            if (failures >= failureThreshold) {
                openUntilEpochMs.set(System.currentTimeMillis() + openDurationMs);
                log.warn("OpenRouter circuit breaker opened for {} ms after {} consecutive transient failures",
                        openDurationMs, failures);
            }
        }
    }
}
