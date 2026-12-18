package ec.edu.espe.pa.nexus;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import jakarta.servlet.Filter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = NexusApplication.class,
        properties = {
                "jwt.secret=01234567890123456789012345678901",
                "spring.datasource.url=jdbc:h2:mem:nexus_load;DB_CLOSE_DELAY=-1"
        }
)
class ConcurrencyLoadTest {
    private static final Logger log = LoggerFactory.getLogger(ConcurrencyLoadTest.class);

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @Test
    void handles200ConcurrentPaginatedRequestsWithZeroErrors() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .build();

        String email = "load-" + UUID.randomUUID() + "@espe.edu.ec";
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Load User\",\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String token = objectMapper.readTree(reg.getResponse().getContentAsString()).get("token").asText();

        int totalRequests = 200;
        ExecutorService pool = Executors.newFixedThreadPool(32);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(totalRequests);
        List<Long> latenciesMs = Collections.synchronizedList(new ArrayList<>(totalRequests));
        AtomicInteger errors = new AtomicInteger(0);

        long suiteStart = System.nanoTime();
        for (int i = 0; i < totalRequests; i++) {
            final String path = (i % 2 == 0) ? "/api/projects?page=0&size=10" : "/api/documents?page=0&size=10";
            pool.submit(() -> {
                try {
                    startGate.await();
                    long t0 = System.nanoTime();
                    mockMvc.perform(get(path).header("Authorization", "Bearer " + token))
                            .andExpect(status().isOk());
                    latenciesMs.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0));
                } catch (Throwable ex) {
                    errors.incrementAndGet();
                } finally {
                    doneGate.countDown();
                }
            });
        }

        startGate.countDown();
        assertThat(doneGate.await(30, TimeUnit.SECONDS)).isTrue();
        long totalDurationMs = Math.max(1, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - suiteStart));
        pool.shutdownNow();

        Collections.sort(latenciesMs);
        double meanMs = latenciesMs.stream().mapToLong(Long::longValue).average().orElse(0);
        long p95Ms = percentile(latenciesMs, 95);
        long p99Ms = percentile(latenciesMs, 99);
        long maxMs = latenciesMs.isEmpty() ? 0 : latenciesMs.get(latenciesMs.size() - 1);
        double throughputRps = (totalRequests * 1000.0) / totalDurationMs;

        log.info("Load test ({} concurrent requests): mean={} ms, p95={} ms, p99={} ms, max={} ms, throughput={} req/s, errors={}",
                totalRequests, String.format("%.2f", meanMs), p95Ms, p99Ms, maxMs,
                String.format("%.1f", throughputRps), errors.get());

        assertThat(errors.get()).isZero();
        assertThat(latenciesMs).hasSize(totalRequests);
    }

    private long percentile(List<Long> sorted, int p) {
        if (sorted.isEmpty()) return 0;
        int index = (int) Math.ceil((p / 100.0) * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(index, sorted.size() - 1)));
    }
}
