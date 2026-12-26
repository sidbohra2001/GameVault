package com.gamevault.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gamevault.cache")
public record CacheProperties(
    long metaTtlMinutes,
    long detailTtlMinutes,
    long discoverTtlMinutes,
    long searchTtlMinutes
) {
    public CacheProperties {
        metaTtlMinutes = metaTtlMinutes <= 0 ? 1440 : metaTtlMinutes;
        detailTtlMinutes = detailTtlMinutes <= 0 ? 60 : detailTtlMinutes;
        discoverTtlMinutes = discoverTtlMinutes <= 0 ? 30 : discoverTtlMinutes;
        searchTtlMinutes = searchTtlMinutes <= 0 ? 10 : searchTtlMinutes;
    }
}
