package ec.edu.espe.pa.nexus.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableCaching
public class CacheConfig {
    public static final String PROJECTS = "projects";
    public static final String DOCUMENTS = "documents";
    public static final String SCHEDULE = "schedule";
    public static final String ASSISTANT_HISTORY = "assistantHistory";

    @Bean
    public CacheManager cacheManager(
            @Value("${nexus.cache.projects-ttl-seconds:300}") long projectsTtlSeconds,
            @Value("${nexus.cache.documents-ttl-seconds:300}") long documentsTtlSeconds,
            @Value("${nexus.cache.schedule-ttl-seconds:120}") long scheduleTtlSeconds,
            @Value("${nexus.cache.assistant-history-ttl-seconds:120}") long assistantHistoryTtlSeconds,
            @Value("${nexus.cache.max-size:500}") long maxSize) {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                buildCache(PROJECTS, projectsTtlSeconds, maxSize),
                buildCache(DOCUMENTS, documentsTtlSeconds, maxSize),
                buildCache(SCHEDULE, scheduleTtlSeconds, maxSize),
                buildCache(ASSISTANT_HISTORY, assistantHistoryTtlSeconds, maxSize)
        ));
        return manager;
    }

    private CaffeineCache buildCache(String name, long ttlSeconds, long maxSize) {
        return new CaffeineCache(name, Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofSeconds(Math.max(1, ttlSeconds)))
                .maximumSize(Math.max(10, maxSize))
                .recordStats()
                .build());
    }
}
