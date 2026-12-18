package ec.edu.espe.pa.nexus.observability;

import ec.edu.espe.pa.nexus.web.RequestIdInterceptor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Aspect
@Component
@Order(1)
public class ServiceTimingAspect {
    private static final Logger log = LoggerFactory.getLogger(ServiceTimingAspect.class);

    private final long slowThresholdMs;

    public ServiceTimingAspect(@Value("${nexus.observability.slow-threshold-ms:1000}") long slowThresholdMs) {
        this.slowThresholdMs = slowThresholdMs;
    }

    @Around("execution(public * ec.edu.espe.pa.nexus..*Service.*(..)) "
            + "|| @annotation(ec.edu.espe.pa.nexus.observability.MonitorExecution)")
    public Object measureDuration(ProceedingJoinPoint joinPoint) throws Throwable {
        String className = joinPoint.getSignature().getDeclaringType().getSimpleName();
        String methodName = joinPoint.getSignature().getName();
        String requestId = RequestIdInterceptor.currentRequestId();

        long startedAt = System.nanoTime();
        boolean failed = false;
        boolean wrappedReactive = false;
        try {
            Object result = joinPoint.proceed();
            if (result instanceof Mono<?> mono) {
                wrappedReactive = true;
                return wrapMono(mono, className, methodName, requestId);
            }
            return result;
        } catch (Throwable throwable) {
            failed = true;
            throw throwable;
        } finally {
            if (!wrappedReactive) {
                long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
                logIfSlow(className, methodName, elapsedMs, requestId, failed ? "ERROR" : "OK");
            }
        }
    }

    private Mono<?> wrapMono(Mono<?> source, String className, String methodName, String requestId) {
        return Mono.defer(() -> {
            long subscribedAt = System.nanoTime();
            AtomicBoolean recorded = new AtomicBoolean(false);
            return source
                    .doOnSuccess(ignored -> recordReactive(recorded, subscribedAt, className, methodName, requestId, "OK"))
                    .doOnError(ignored -> recordReactive(recorded, subscribedAt, className, methodName, requestId, "ERROR"))
                    .doOnCancel(() -> recordReactive(recorded, subscribedAt, className, methodName, requestId, "CANCEL"));
        });
    }

    private void recordReactive(AtomicBoolean recorded, long subscribedAt, String className,
                                String methodName, String requestId, String outcome) {
        if (recorded.compareAndSet(false, true)) {
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - subscribedAt);
            logIfSlow(className, methodName, elapsedMs, requestId, outcome);
        }
    }

    private void logIfSlow(String className, String methodName, long elapsedMs, String requestId, String outcome) {
        if (elapsedMs >= slowThresholdMs) {
            if (requestId != null) {
                log.warn("Slow operation {}.{} took {} ms (threshold={} ms, outcome={}, requestId={})",
                        className, methodName, elapsedMs, slowThresholdMs, outcome, requestId);
            } else {
                log.warn("Slow operation {}.{} took {} ms (threshold={} ms, outcome={})",
                        className, methodName, elapsedMs, slowThresholdMs, outcome);
            }
        }
    }
}
