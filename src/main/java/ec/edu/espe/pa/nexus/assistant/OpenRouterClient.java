package ec.edu.espe.pa.nexus.assistant;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ec.edu.espe.pa.nexus.observability.MonitorExecution;
import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutException;
import io.netty.handler.timeout.ReadTimeoutHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class OpenRouterClient {
    private static final Logger log = LoggerFactory.getLogger(OpenRouterClient.class);

    private final ObjectMapper objectMapper;
    private final WebClient webClient;
    private final OpenRouterResilienceGuard resilienceGuard;
    private final String apiKey;
    private final String model;
    private final String siteUrl;
    private final String appName;

    public OpenRouterClient(
            ObjectMapper objectMapper,
            OpenRouterResilienceGuard resilienceGuard,
            @Value("${openrouter.base-url:https://openrouter.ai/api/v1}") String baseUrl,
            @Value("${openrouter.api-key:}") String apiKey,
            @Value("${openrouter.model:openrouter/auto}") String model,
            @Value("${openrouter.site-url:http://localhost:5173}") String siteUrl,
            @Value("${openrouter.app-name:Nexus Study}") String appName,
            @Value("${openrouter.connect-timeout-ms:10000}") int connectTimeoutMs,
            @Value("${openrouter.read-timeout-ms:30000}") long readTimeoutMs,
            @Value("${openrouter.max-connections:50}") int maxConnections,
            @Value("${openrouter.pending-acquire-max-count:100}") int pendingAcquireMaxCount,
            @Value("${openrouter.pending-acquire-timeout-ms:5000}") long pendingAcquireTimeoutMs) {
        this.objectMapper = objectMapper;
        this.resilienceGuard = resilienceGuard;
        this.apiKey = apiKey;
        this.model = model;
        this.siteUrl = siteUrl;
        this.appName = appName;

        ConnectionProvider connectionProvider = ConnectionProvider.builder("openrouter-pool")
                .maxConnections(Math.max(1, maxConnections))
                .pendingAcquireMaxCount(Math.max(1, pendingAcquireMaxCount))
                .pendingAcquireTimeout(Duration.ofMillis(Math.max(100, pendingAcquireTimeoutMs)))
                .build();

        HttpClient httpClient = HttpClient.create(connectionProvider)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, Math.max(100, connectTimeoutMs))
                .responseTimeout(Duration.ofMillis(Math.max(500, readTimeoutMs)))
                .doOnConnected(conn -> conn.addHandlerLast(
                        new ReadTimeoutHandler(Math.max(500, readTimeoutMs), TimeUnit.MILLISECONDS)));

        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    @MonitorExecution
    public Mono<String> answer(String question, String context) {
        if (!isConfigured()) {
            return Mono.error(new OpenRouterPermanentException(
                    "Configura OPENROUTER_API_KEY en el archivo .env para habilitar el asistente IA"));
        }

        String serializedPayload;
        try {
            serializedPayload = objectMapper.writeValueAsString(buildPayload(question, context));
        } catch (JsonProcessingException exception) {
            return Mono.error(new OpenRouterPermanentException("No se pudo serializar la solicitud de IA", exception));
        }

        Mono<String> request = webClient.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .header("HTTP-Referer", siteUrl)
                .header("X-Title", appName)
                .bodyValue(serializedPayload)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, response ->
                        response.bodyToMono(String.class).defaultIfEmpty("")
                                .flatMap(body -> Mono.error(new OpenRouterPermanentException(
                                        "Error HTTP " + response.statusCode().value() + " al consultar OpenRouter"))))
                .onStatus(HttpStatusCode::is5xxServerError, response ->
                        response.bodyToMono(String.class).defaultIfEmpty("")
                                .flatMap(body -> Mono.error(new OpenRouterTransientException(
                                        "Error temporal HTTP " + response.statusCode().value() + " en OpenRouter"))))
                .bodyToMono(String.class)
                .flatMap(this::extractAnswer)
                .onErrorMap(this::isNetworkOrTimeoutError, exception ->
                        new OpenRouterTransientException("Error de red o timeout al consultar OpenRouter", exception))
                .doOnCancel(() -> log.warn("Solicitud a OpenRouter cancelada por el cliente"));

        return resilienceGuard.protect(request);
    }

    private Map<String, Object> buildPayload(String question, String context) {
        String systemPrompt = """
                Eres Nexus Study, un asistente académico para estudiantes universitarios.
                Responde siempre en español, de forma clara, ordenada y práctica.
                Puedes crear planes de estudio, explicar conceptos, resumir documentos y proponer horarios.
                Si el estudiante adjunta el texto de un documento, básate en ese contenido y cita ideas clave.
                Si no sabes algo, dilo con honestidad y sugiere cómo investigarlo.
                Usa listas y secciones cortas cuando ayuden a estudiar mejor.
                """;

        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append("Pregunta del estudiante:\n").append(question);
        if (context != null && !context.isBlank()) {
            String excerpt = context.substring(0, Math.min(context.length(), 8_000));
            userPrompt.append("\n\nTexto del documento para consultar:\n").append(excerpt);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("temperature", 0.6);
        payload.put("max_tokens", 1_200);
        payload.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt.toString())));
        return payload;
    }

    private Mono<String> extractAnswer(String raw) {
        try {
            JsonNode root = objectMapper.readTree(raw == null ? "{}" : raw);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) {
                String providerError = root.path("error").path("message").asText("respuesta vacía del proveedor");
                return Mono.error(new OpenRouterPermanentException(providerError));
            }
            return Mono.just(content.trim());
        } catch (JsonProcessingException exception) {
            return Mono.error(new OpenRouterPermanentException("Respuesta inválida del proveedor de IA", exception));
        }
    }

    private boolean isNetworkOrTimeoutError(Throwable throwable) {
        if (throwable instanceof OpenRouterException) {
            return false;
        }
        return throwable instanceof WebClientRequestException
                || throwable instanceof TimeoutException
                || throwable instanceof ReadTimeoutException
                || throwable instanceof IOException
                || (throwable.getCause() != null && isNetworkOrTimeoutError(throwable.getCause()));
    }
}
