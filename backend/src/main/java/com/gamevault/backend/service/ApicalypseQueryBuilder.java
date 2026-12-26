package com.gamevault.backend.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds sanitized IGDB v4 Apicalypse POST query bodies.
 */
public final class ApicalypseQueryBuilder {

    public static final String SUMMARY_FIELDS =
        "id,name,summary,rating,aggregated_rating,first_release_date,"
            + "cover.image_id,genres.name,platforms.name,platforms.abbreviation";

    public static final String DETAIL_FIELDS =
        SUMMARY_FIELDS + ",storyline,rating_count,screenshots.image_id,artworks.image_id,"
            + "videos.name,videos.video_id,game_modes.name,themes.name,"
            + "involved_companies.developer,involved_companies.publisher,involved_companies.company.name,"
            + "websites.url,websites.category,"
            + "similar_games.id,similar_games.name,similar_games.rating,similar_games.aggregated_rating,"
            + "similar_games.first_release_date,similar_games.cover.image_id,similar_games.genres.name,"
            + "similar_games.platforms.name,similar_games.platforms.abbreviation,similar_games.summary";

    private ApicalypseQueryBuilder() {}

    public static String trending(int limit) {
        long now = Instant.now().getEpochSecond();
        return "fields " + SUMMARY_FIELDS + "; "
            + "where cover != null & first_release_date <= " + now + " & rating_count > 15; "
            + "sort hypes desc; "
            + "limit " + clamp(limit, 1, 50) + ";";
    }

    public static String topRated(int limit) {
        return "fields " + SUMMARY_FIELDS + "; "
            + "where cover != null & aggregated_rating != null & total_rating_count > 50; "
            + "sort aggregated_rating desc; "
            + "limit " + clamp(limit, 1, 50) + ";";
    }

    public static String upcoming(int limit) {
        long now = Instant.now().getEpochSecond();
        return "fields " + SUMMARY_FIELDS + "; "
            + "where cover != null & first_release_date > " + now + "; "
            + "sort first_release_date asc; "
            + "limit " + clamp(limit, 1, 50) + ";";
    }

    public static String recentlyReleased(int limit) {
        long now = Instant.now().getEpochSecond();
        return "fields " + SUMMARY_FIELDS + "; "
            + "where cover != null & first_release_date != null & first_release_date <= " + now + "; "
            + "sort first_release_date desc; "
            + "limit " + clamp(limit, 1, 50) + ";";
    }

    public static String search(
        String query,
        Long genreId,
        Long platformId,
        Integer year,
        String sort,
        int page,
        int size
    ) {
        int safeSize = clamp(size, 1, 50);
        int offset = Math.max(0, page) * safeSize;
        StringBuilder sb = new StringBuilder();
        sb.append("fields ").append(SUMMARY_FIELDS).append("; ");

        String sanitizedQuery = sanitizeSearch(query);
        if (!sanitizedQuery.isEmpty()) {
            sb.append("search \"").append(sanitizedQuery).append("\"; ");
        }

        List<String> whereParts = new ArrayList<>();
        whereParts.add("cover != null");
        if (genreId != null && genreId > 0) {
            whereParts.add("genres = (" + genreId + ")");
        }
        if (platformId != null && platformId > 0) {
            whereParts.add("platforms = (" + platformId + ")");
        }
        if (year != null && year >= 1970 && year <= 2100) {
            long start = LocalDate.of(year, 1, 1).atStartOfDay().toEpochSecond(ZoneOffset.UTC);
            long end = LocalDate.of(year, 12, 31).atTime(23, 59, 59).toEpochSecond(ZoneOffset.UTC);
            whereParts.add("first_release_date >= " + start + " & first_release_date <= " + end);
        }
        sb.append("where ").append(String.join(" & ", whereParts)).append("; ");

        // IGDB disallows combining 'search' with 'sort' on /games
        if (sanitizedQuery.isEmpty()) {
            sb.append("sort ").append(resolveSort(sort)).append("; ");
        }

        sb.append("limit ").append(safeSize).append("; offset ").append(offset).append(";");
        return sb.toString();
    }

    public static String detailById(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Game id must be positive.");
        }
        return "fields " + DETAIL_FIELDS + "; where id = " + id + "; limit 1;";
    }

    public static String genres() {
        return "fields id,name,slug; sort name asc; limit 50;";
    }

    public static String popularPlatforms() {
        return "fields id,name,slug,abbreviation; where category = (1,4,5,6); sort name asc; limit 50;";
    }

    public static String sanitizeSearch(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\"", "")
            .replace("\\", "")
            .replace(";", "")
            .trim();
    }

    private static String resolveSort(String sort) {
        if (sort == null) {
            return "total_rating_count desc";
        }
        return switch (sort.trim().toLowerCase()) {
            case "rating" -> "aggregated_rating desc";
            case "newest", "release_desc" -> "first_release_date desc";
            case "oldest", "release_asc" -> "first_release_date asc";
            case "title", "name" -> "name asc";
            default -> "total_rating_count desc";
        };
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
