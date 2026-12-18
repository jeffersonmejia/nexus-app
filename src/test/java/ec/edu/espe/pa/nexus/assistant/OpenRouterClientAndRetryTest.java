package ec.edu.espe.pa.nexus.assistant;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import ec.edu.espe.pa.nexus.observability.OpenRouterRetryAspect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import reactor.test.StepVerifier;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class OpenRouterClientAndRetryTest {

    private HttpServer server;
    private String baseUrl;
    private AtomicInteger requestCounter;
    private volatile int statusToReturn = 200;
    private volatile int failFirstN = 0;
    private volatile long artificialDelayMs = 0;

    @BeforeEach
    void setUp() throws IOException {
        requestCounter = new AtomicInteger(0);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/chat/completions", exchange -> {
            int attempt = requestCounter.incrementAndGet();
            if (artificialDelayMs > 0) {
                try {
                    Thread.sleep(artificialDelayMs);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
            int code = attempt <= failFirstN ? statusToReturn : 200;
            String body = code == 200
                    ? "{\"choices\":[{\"message\":{\"content\":\"Respuesta generada por IA\"}}]}"
                    : "{\"error\":{\"message\":\"Error simulado " + code + "\"}}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(code, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private OpenRouterClient proxiedClient(int maxAttempts, long timeoutBudgetMs) {
        OpenRouterResilienceGuard guard = new OpenRouterResilienceGuard(10, 5, 5_000);
        OpenRouterClient raw = new OpenRouterClient(
                new ObjectMapper(), guard, baseUrl, "test-api-key", "openrouter/auto",
                "http://localhost:5173", "Nexus Test", 2_000, 5_000, 10, 20, 2_000);
        AspectJProxyFactory factory = new AspectJProxyFactory(raw);
        factory.addAspect(new OpenRouterRetryAspect(maxAttempts, 50, 150, timeoutBudgetMs));
        return factory.getProxy();
    }

    @Test
    void retriesTransient5xxAndSucceedsOnThirdAttempt() {
        statusToReturn = 503;
        failFirstN = 2;
        OpenRouterClient client = proxiedClient(3, 5_000);

        StepVerifier.create(client.answer("¿Qué es AOP?", null))
                .expectNext("Respuesta generada por IA")
                .verifyComplete();

        assertThat(requestCounter.get()).isEqualTo(3);
    }

    @Test
    void doesNotRetryPermanent4xxErrors() {
        statusToReturn = 401;
        failFirstN = 5;
        OpenRouterClient client = proxiedClient(3, 5_000);

        StepVerifier.create(client.answer("¿Qué es AOP?", null))
                .expectError(OpenRouterPermanentException.class)
                .verify();

        assertThat(requestCounter.get()).isEqualTo(1);
    }

    @Test
    void enforcesTimeoutBudget() {
        artificialDelayMs = 800;
        OpenRouterClient client = proxiedClient(2, 500);

        StepVerifier.create(client.answer("¿Qué es WebClient?", null))
                .expectError(OpenRouterTransientException.class)
                .verify();
    }
}
