package com.gamevault.backend.dto;

import java.util.List;

public record DiscoverResponseDto(
    String mode,
    List<GameSummaryDto> trending,
    List<GameSummaryDto> topRated,
    List<GameSummaryDto> upcoming,
    List<GameSummaryDto> recentlyReleased
) {}
