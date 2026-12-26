package com.gamevault.backend.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;
import java.util.List;

@Configuration
public class AppConfig implements WebMvcConfigurer {

    public static final String CACHE_META_FILTERS = "metaFilters";
    public static final String CACHE_GAME_DETAILS = "gameDetails";
    public static final String CACHE_DISCOVER = "discoverFeed";
    public static final String CACHE_SEARCH = "gameSearch";

    @Bean
    public CacheManager cacheManager(CacheProperties props) {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
            buildCache(CACHE_META_FILTERS, props.metaTtlMinutes(), 20),
            buildCache(CACHE_GAME_DETAILS, props.detailTtlMinutes(), 500),
            buildCache(CACHE_DISCOVER, props.discoverTtlMinutes(), 10),
            buildCache(CACHE_SEARCH, props.searchTtlMinutes(), 300)
        ));
        return manager;
    }

    private CaffeineCache buildCache(String name, long ttlMinutes, long maxSize) {
        return new CaffeineCache(
            name,
            Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(ttlMinutes))
                .maximumSize(maxSize)
                .recordStats()
                .build()
        );
    }

    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins("*")
            .allowedMethods("GET", "OPTIONS");
    }
}
