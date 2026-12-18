package ec.edu.espe.pa.nexus;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import ec.edu.espe.pa.nexus.assistant.AssistantPersistenceService;
import ec.edu.espe.pa.nexus.assistant.AssistantService;
import ec.edu.espe.pa.nexus.config.CacheConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import jakarta.servlet.Filter;
import org.springframework.beans.factory.annotation.Qualifier;
import java.lang.reflect.Method;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = NexusApplication.class,
        properties = {
                "jwt.secret=01234567890123456789012345678901",
                "spring.datasource.url=jdbc:h2:mem:nexus_integration;DB_CLOSE_DELAY=-1",
                "openrouter.api-key="
        }
)
class PaginationAndCacheIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    private MockMvc mockMvc;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .build();

        String uniqueEmail = "user-" + UUID.randomUUID() + "@espe.edu.ec";
        String registerPayload = """
                {"name":"Estudiante Test","email":"%s","password":"Password123!"}
                """.formatted(uniqueEmail);

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        token = json.get("token").asText();
    }

    @Test
    void assistantAskIsNotTransactionalWhilePersistenceServiceIs() throws Exception {
        Method askMethod = AssistantService.class.getMethod("ask", String.class, String.class);
        assertThat(askMethod.isAnnotationPresent(Transactional.class)).isFalse();

        Method saveMethod = AssistantPersistenceService.class.getMethod(
                "saveMessage", UUID.class, Long.class, String.class, String.class,
                ec.edu.espe.pa.nexus.assistant.AssistantResponseSource.class);
        assertThat(saveMethod.isAnnotationPresent(Transactional.class)).isTrue();
    }

    @Test
    void paginatesProjectsDocumentsScheduleAndAssistantHistoryAndValidatesBounds() throws Exception {
        // Create 3 projects
        for (int i = 1; i <= 3; i++) {
            String body = """
                    {"name":"Proyecto %d","course":"PA","progress":50,"color":"#2563eb","due":"2026-12-31","steps":"Paso 1","stages":[]}
                    """.formatted(i);
            mockMvc.perform(post("/api/projects")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated());
        }

        // Create 2 documents
        for (int i = 1; i <= 2; i++) {
            String body = """
                    {"name":"Doc %d.pdf","size":"120 KB","pages":2,"text":"Contenido %d","added":"Hoy"}
                    """.formatted(i, i);
            mockMvc.perform(post("/api/documents")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated());
        }

        // Create 2 schedule events
        for (int i = 1; i <= 2; i++) {
            String body = """
                    {"title":"Clase %d","course":"PA","type":"CLASS","date":"2026-12-2%d","startTime":"08:00","endTime":"10:00","notes":"Nota","done":false}
                    """.formatted(i, i);
            mockMvc.perform(post("/api/schedule")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated());
        }

        // Verify paginated projects (page=0, size=2)
        mockMvc.perform(get("/api/projects?page=0&size=2")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        // Verify out-of-range page returns empty content with coherent metadata
        mockMvc.perform(get("/api/projects?page=10&size=2")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(3));

        // Verify documents and schedule pagination
        mockMvc.perform(get("/api/documents?page=0&size=1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2));

        mockMvc.perform(get("/api/schedule?page=0&size=1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2));

        // Verify invalid pagination bounds return 400
        mockMvc.perform(get("/api/projects?page=-1&size=10").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents?page=0&size=0").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/schedule?page=0&size=101").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/assistant/messages?page=-2&size=10").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        // Verify async non-blocking POST /api/assistant/messages with fallback + paginated history
        MvcResult asyncResult = mockMvc.perform(post("/api/assistant/messages")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Explica Spring AOP\",\"context\":\"\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(asyncResult))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fallback").value(true))
                .andExpect(jsonPath("$.source").value("FALLBACK"));

        mockMvc.perform(get("/api/assistant/messages?page=0&size=10")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].source").value("FALLBACK"))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void cachesReadQueriesAndEvictsOnWrite() throws Exception {
        CaffeineCache projectsCache = (CaffeineCache) cacheManager.getCache(CacheConfig.PROJECTS);
        assertThat(projectsCache).isNotNull();
        Cache<Object, Object> nativeCache = projectsCache.getNativeCache();
        long hitsBefore = nativeCache.stats().hitCount();

        // First call populates cache
        mockMvc.perform(get("/api/projects?page=0&size=10").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));

        // Second call hits cache
        mockMvc.perform(get("/api/projects?page=0&size=10").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));

        assertThat(nativeCache.stats().hitCount()).isGreaterThan(hitsBefore);

        // Creating a project evicts cache so the next read sees the new project immediately
        mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Nuevo Proyecto","course":"PA","progress":10,"color":"#16a34a","due":"2026-12-31","steps":"Inicio","stages":[]}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/projects?page=0&size=10").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }
}
