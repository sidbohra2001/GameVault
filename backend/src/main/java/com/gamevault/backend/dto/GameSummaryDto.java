package com.gamevault.backend.dto;

import java.util.List;

public record GameSummaryDto(
    long id,
    String title,
    String coverUrl,
    Double rating,
    Double aggregatedRating,
    String releaseDate,
    Integer releaseYear,
    List<String> genres,
    List<String> platforms,
    String summary
) {}
