package ec.edu.espe.pa.nexus.observability;

import ec.edu.espe.pa.nexus.web.RequestIdInterceptor;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class ServiceExceptionLoggingAspect {
    private static final Logger log = LoggerFactory.getLogger(ServiceExceptionLoggingAspect.class);

    @AfterThrowing(
            pointcut = "execution(public * ec.edu.espe.pa.nexus.service.WorkspaceService.*(..)) "
                    + "|| execution(public * ec.edu.espe.pa.nexus.service.AuthService.*(..)) "
                    + "|| execution(public * ec.edu.espe.pa.nexus.assistant.AssistantService.*(..))",
            throwing = "exception"
    )
    public void logServiceException(JoinPoint joinPoint, Throwable exception) {
        String serviceName = joinPoint.getSignature().getDeclaringType().getSimpleName();
        String methodName = joinPoint.getSignature().getName();
        String exceptionType = exception.getClass().getSimpleName();
        String message = exception.getMessage();
        String requestId = RequestIdInterceptor.currentRequestId();

        if (requestId != null) {
            log.error("Unhandled exception in {}.{} [requestId={}]: {} - {}",
                    serviceName, methodName, requestId, exceptionType, message, exception);
        } else {
            log.error("Unhandled exception in {}.{}: {} - {}",
                    serviceName, methodName, exceptionType, message, exception);
        }
    }
}
