package com.gamevault.backend.dto;

import java.util.Map;

public record HealthResponseDto(
    String status,
    String mode,
    String authSource,
    boolean liveConfigured,
    Map<String, Long> cacheEntries
) {}
