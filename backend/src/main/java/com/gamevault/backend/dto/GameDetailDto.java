package com.gamevault.backend.dto;

import java.util.List;

public record GameDetailDto(
    long id,
    String title,
    String coverUrl,
    String backdropUrl,
    Double rating,
    Double aggregatedRating,
    Integer ratingCount,
    String releaseDate,
    Integer releaseYear,
    String summary,
    String storyline,
    List<String> genres,
    List<String> platforms,
    List<String> developers,
    List<String> publishers,
    List<String> gameModes,
    List<String> themes,
    List<String> screenshots,
    List<TrailerDto> trailers,
    List<GameSummaryDto> similarGames,
    String websiteUrl
) {
    public record TrailerDto(String name, String youtubeId) {}
}
