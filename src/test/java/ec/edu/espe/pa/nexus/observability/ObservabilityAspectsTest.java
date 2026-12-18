package ec.edu.espe.pa.nexus.observability;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import ec.edu.espe.pa.nexus.dto.AuthDtos.LoginRequest;
import ec.edu.espe.pa.nexus.exception.UnauthorizedException;
import ec.edu.espe.pa.nexus.repository.UserRepository;
import ec.edu.espe.pa.nexus.security.CurrentUser;
import ec.edu.espe.pa.nexus.security.JwtService;
import ec.edu.espe.pa.nexus.service.AuthService;
import ec.edu.espe.pa.nexus.web.RequestIdInterceptor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ObservabilityAspectsTest {

    private ListAppender<ILoggingEvent> timingAppender;
    private ListAppender<ILoggingEvent> exceptionAppender;

    @BeforeEach
    void setUp() {
        timingAppender = new ListAppender<>();
        timingAppender.start();
        ((Logger) LoggerFactory.getLogger(ServiceTimingAspect.class)).addAppender(timingAppender);

        exceptionAppender = new ListAppender<>();
        exceptionAppender.start();
        ((Logger) LoggerFactory.getLogger(ServiceExceptionLoggingAspect.class)).addAppender(exceptionAppender);
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
        ((Logger) LoggerFactory.getLogger(ServiceTimingAspect.class)).detachAppender(timingAppender);
        ((Logger) LoggerFactory.getLogger(ServiceExceptionLoggingAspect.class)).detachAppender(exceptionAppender);
    }

    @Test
    void timingAspectLogsOnlySlowOperationsAsWarnWithRequestId() {
        ServiceTimingAspect aspect = new ServiceTimingAspect(40);
        AspectJProxyFactory factory = new AspectJProxyFactory(new SampleMonitoredClient());
        factory.addAspect(aspect);
        SampleMonitoredClient proxy = factory.getProxy();

        MDC.put(RequestIdInterceptor.MDC_KEY, "11111111-2222-3333-4444-555555555555");

        assertThat(proxy.fastCall()).isEqualTo("fast");
        assertThat(timingAppender.list).isEmpty();

        assertThat(proxy.slowCall()).isEqualTo("slow");
        assertThat(timingAppender.list).hasSize(1);
        ILoggingEvent event = timingAppender.list.get(0);
        assertThat(event.getLevel()).isEqualTo(Level.WARN);
        assertThat(event.getFormattedMessage())
                .contains("SampleMonitoredClient.slowCall")
                .contains("11111111-2222-3333-4444-555555555555");
    }

    @Test
    void timingAspectMeasuresReactiveMonoFromSubscriptionToCompletion() {
        ServiceTimingAspect aspect = new ServiceTimingAspect(40);
        AspectJProxyFactory factory = new AspectJProxyFactory(new SampleMonitoredClient());
        factory.addAspect(aspect);
        SampleMonitoredClient proxy = factory.getProxy();

        MDC.put(RequestIdInterceptor.MDC_KEY, "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");

        Mono<String> deferred = proxy.slowReactiveCall();
        // Creating the Mono must not log yet
        assertThat(timingAppender.list).isEmpty();

        StepVerifier.create(deferred)
                .expectNext("reactive-ok")
                .verifyComplete();

        assertThat(timingAppender.list).hasSize(1);
        ILoggingEvent event = timingAppender.list.get(0);
        assertThat(event.getLevel()).isEqualTo(Level.WARN);
        assertThat(event.getFormattedMessage())
                .contains("SampleMonitoredClient.slowReactiveCall")
                .contains("outcome=OK")
                .contains("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
    }

    @Test
    void timingAspectMeasuresThrowingOperationsWithoutSwallowing() {
        ServiceTimingAspect aspect = new ServiceTimingAspect(30);
        AspectJProxyFactory factory = new AspectJProxyFactory(new SampleMonitoredClient());
        factory.addAspect(aspect);
        SampleMonitoredClient proxy = factory.getProxy();

        assertThatThrownBy(proxy::slowFailure)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("boom");

        assertThat(timingAppender.list).hasSize(1);
        assertThat(timingAppender.list.get(0).getFormattedMessage())
                .contains("SampleMonitoredClient.slowFailure")
                .contains("outcome=ERROR");
    }

    @Test
    void exceptionAspectLogsServiceErrorWithoutArgumentsAndPropagatesException() {
        UserRepository users = Mockito.mock(UserRepository.class);
        Mockito.when(users.findByEmailIgnoreCase("student@espe.edu.ec")).thenReturn(Optional.empty());
        AuthService target = new AuthService(
                users,
                Mockito.mock(PasswordEncoder.class),
                Mockito.mock(JwtService.class),
                Mockito.mock(CurrentUser.class));

        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(new ServiceExceptionLoggingAspect());
        AuthService proxy = factory.getProxy();

        String secretPassword = "SuperSecretPassword123!";
        assertThatThrownBy(() -> proxy.login(new LoginRequest("student@espe.edu.ec", secretPassword)))
                .isInstanceOf(UnauthorizedException.class);

        assertThat(exceptionAppender.list).hasSize(1);
        ILoggingEvent event = exceptionAppender.list.get(0);
        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
        assertThat(event.getFormattedMessage())
                .contains("AuthService.login")
                .contains("UnauthorizedException")
                .doesNotContain(secretPassword);
        assertThat(event.getThrowableProxy()).isNotNull();
    }

    static class SampleMonitoredClient {
        @MonitorExecution
        public String fastCall() {
            return "fast";
        }

        @MonitorExecution
        public String slowCall() {
            sleep(60);
            return "slow";
        }

        @MonitorExecution
        public Mono<String> slowReactiveCall() {
            return Mono.delay(Duration.ofMillis(60)).thenReturn("reactive-ok");
        }

        @MonitorExecution
        public String slowFailure() {
            sleep(50);
            throw new IllegalStateException("boom");
        }

        private void sleep(long ms) {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
