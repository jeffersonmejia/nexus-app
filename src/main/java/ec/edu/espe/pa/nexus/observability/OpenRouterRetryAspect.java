package ec.edu.espe.pa.nexus.observability;

import ec.edu.espe.pa.nexus.assistant.OpenRouterPermanentException;
import ec.edu.espe.pa.nexus.assistant.OpenRouterTransientException;
import io.netty.handler.timeout.ReadTimeoutException;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeoutException;

@Aspect
@Component
@Order(2)
public class OpenRouterRetryAspect {
    private static final Logger log = LoggerFactory.getLogger(OpenRouterRetryAspect.class);

    private final int maxAttempts;
    private final long initialBackoffMs;
    private final long maxBackoffMs;
    private final long timeoutBudgetMs;

    public OpenRouterRetryAspect(
            @Value("${openrouter.retry.max-attempts:3}") int maxAttempts,
            @Value("${openrouter.retry.initial-backoff-ms:1000}") long initialBackoffMs,
            @Value("${openrouter.retry.max-backoff-ms:4000}") long maxBackoffMs,
            @Value("${openrouter.timeout-budget-ms:45000}") long timeoutBudgetMs) {
        this.maxAttempts = Math.max(1, maxAttempts);
        this.initialBackoffMs = Math.max(50, initialBackoffMs);
        this.maxBackoffMs = Math.max(this.initialBackoffMs, maxBackoffMs);
        this.timeoutBudgetMs = Math.max(500, timeoutBudgetMs);
    }

    @Around("execution(* ec.edu.espe.pa.nexus.assistant.OpenRouterClient.answer(..))")
    @SuppressWarnings("unchecked")
    public Object applyRetryPolicy(ProceedingJoinPoint joinPoint) throws Throwable {
        Object result = joinPoint.proceed();
        if (!(result instanceof Mono<?> mono)) {
            return result;
        }

        Mono<String> source = (Mono<String>) mono;
        int maxRetries = maxAttempts - 1;
        Mono<String> resilient = source;

        if (maxRetries > 0) {
            Retry retrySpec = Retry.backoff(maxRetries, Duration.ofMillis(initialBackoffMs))
                    .maxBackoff(Duration.ofMillis(maxBackoffMs))
                    .filter(OpenRouterRetryAspect::isRetryable)
                    .doBeforeRetry(signal -> log.warn("Retrying OpenRouter call (attempt {}/{}) due to: {}",
                            signal.totalRetries() + 2, maxAttempts, signal.failure().getMessage()))
                    .onRetryExhaustedThrow((spec, signal) -> signal.failure());
            resilient = resilient.retryWhen(retrySpec);
        }

        return resilient
                .timeout(Duration.ofMillis(timeoutBudgetMs))
                .onErrorMap(TimeoutException.class, ex -> new OpenRouterTransientException(
                        "Se agotó el presupuesto de tiempo (" + timeoutBudgetMs + " ms) al consultar OpenRouter", ex));
    }

    public static boolean isRetryable(Throwable throwable) {
        if (throwable == null || throwable instanceof OpenRouterPermanentException) {
            return false;
        }
        return throwable instanceof OpenRouterTransientException
                || throwable instanceof WebClientRequestException
                || throwable instanceof TimeoutException
                || throwable instanceof ReadTimeoutException
                || throwable instanceof IOException;
    }
}
