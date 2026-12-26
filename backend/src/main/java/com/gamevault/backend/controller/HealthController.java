package com.gamevault.backend.controller;

import com.gamevault.backend.config.IgdbProperties;
import com.gamevault.backend.dto.HealthResponseDto;
import com.gamevault.backend.service.GameService;
import com.gamevault.backend.service.TwitchTokenService;
import com.github.benmanes.caffeine.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class HealthController {

    private final GameService gameService;
    private final TwitchTokenService tokenService;
    private final IgdbProperties properties;
    private final CacheManager cacheManager;

    public HealthController(
        GameService gameService,
        TwitchTokenService tokenService,
        IgdbProperties properties,
        CacheManager cacheManager
    ) {
        this.gameService = gameService;
        this.tokenService = tokenService;
        this.properties = properties;
        this.cacheManager = cacheManager;
    }

    @GetMapping("/health")
    public HealthResponseDto health() {
        Map<String, Long> cacheEntries = new LinkedHashMap<>();
        for (String name : cacheManager.getCacheNames()) {
            var c = cacheManager.getCache(name);
            if (c instanceof CaffeineCache cc) {
                Cache<Object, Object> nativeCache = cc.getNativeCache();
                cacheEntries.put(name, nativeCache.estimatedSize());
            }
        }
        return new HealthResponseDto(
            "ok",
            gameService.getActiveMode(),
            tokenService.getAuthSource(),
            properties.isLiveConfigured(),
            cacheEntries
        );
    }
}
