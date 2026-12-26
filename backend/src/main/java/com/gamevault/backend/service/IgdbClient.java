package com.gamevault.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.gamevault.backend.config.IgdbProperties;
import com.gamevault.backend.dto.FilterOptionDto;
import com.gamevault.backend.dto.GameDetailDto;
import com.gamevault.backend.dto.GameSummaryDto;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Rate-limited client for IGDB v4 endpoints (<= 4 req/s).
 */
@Service
public class IgdbClient {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final IgdbProperties properties;
    private final TwitchTokenService tokenService;
    private final RestClient restClient;
    private final ReentrantLock rateLock = new ReentrantLock();
    private long lastRequestNanos = 0L;

    public IgdbClient(
        IgdbProperties properties,
        TwitchTokenService tokenService,
        RestClient.Builder restClientBuilder
    ) {
        this.properties = properties;
        this.tokenService = tokenService;
        this.restClient = restClientBuilder.baseUrl(properties.apiBaseUrl()).build();
    }

    public List<GameSummaryDto> queryGames(String apicalypse) {
        JsonNode node = postQuery("/games", apicalypse);
        return mapSummaryList(node);
    }

    public Optional<GameDetailDto> queryGameDetail(long id) {
        JsonNode node = postQuery("/games", ApicalypseQueryBuilder.detailById(id));
        if (node == null || !node.isArray() || node.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(mapDetail(node.get(0)));
    }

    public List<FilterOptionDto> queryGenres() {
        return mapFilterOptions(postQuery("/genres", ApicalypseQueryBuilder.genres()));
    }

    public List<FilterOptionDto> queryPlatforms() {
        return mapFilterOptions(postQuery("/platforms", ApicalypseQueryBuilder.popularPlatforms()));
    }

    private JsonNode postQuery(String path, String body) {
        try {
            return executePost(path, body);
        } catch (HttpClientErrorException.Unauthorized ex) {
            if (properties.hasClientCredentials()) {
                tokenService.invalidateToken();
                return executePost(path, body);
            }
            throw ex;
        }
    }

    private JsonNode executePost(String path, String body) {
        awaitRateSlot();
        String token = tokenService.getAccessToken();
        return restClient.post()
            .uri(path)
            .header("Client-ID", properties.clientId())
            .header("Authorization", "Bearer " + token)
            .accept(MediaType.APPLICATION_JSON)
            .contentType(MediaType.TEXT_PLAIN)
            .body(body)
            .retrieve()
            .body(JsonNode.class);
    }

    private void awaitRateSlot() {
        long minIntervalNanos = 1_000_000_000L / properties.rateLimitPerSecond();
        rateLock.lock();
        try {
            long now = System.nanoTime();
            long waitNanos = (lastRequestNanos + minIntervalNanos) - now;
            if (waitNanos > 0) {
                try {
                    Thread.sleep(waitNanos / 1_000_000L, (int) (waitNanos % 1_000_000L));
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
            lastRequestNanos = System.nanoTime();
        } finally {
            rateLock.unlock();
        }
    }

    private List<GameSummaryDto> mapSummaryList(JsonNode array) {
        List<GameSummaryDto> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                if (item.has("id") && item.has("name")) {
                    out.add(mapSummary(item));
                }
            }
        }
        return out;
    }

    private GameSummaryDto mapSummary(JsonNode n) {
        String coverHash = n.path("cover").path("image_id").asText("");
        ReleaseInfo rel = parseRelease(n.path("first_release_date"));
        return new GameSummaryDto(
            n.path("id").asLong(),
            n.path("name").asText("Untitled"),
            imageUrl(coverHash, "t_cover_big"),
            roundRating(n.path("rating")),
            roundRating(n.path("aggregated_rating")),
            rel.isoDate,
            rel.year,
            extractNames(n.path("genres"), "name"),
            extractPlatforms(n.path("platforms")),
            n.path("summary").asText("")
        );
    }

    private GameDetailDto mapDetail(JsonNode n) {
        String coverHash = n.path("cover").path("image_id").asText("");
        List<String> screenshots = new ArrayList<>();
        JsonNode shots = n.path("screenshots");
        if (shots.isArray()) {
            for (JsonNode s : shots) {
                String id = s.path("image_id").asText("");
                if (!id.isEmpty()) {
                    screenshots.add(imageUrl(id, "t_screenshot_big"));
                }
            }
        }
        String backdropUrl = !screenshots.isEmpty() ? screenshots.get(0) : imageUrl(coverHash, "t_1080p");
        JsonNode artworks = n.path("artworks");
        if (artworks.isArray() && !artworks.isEmpty()) {
            String artId = artworks.get(0).path("image_id").asText("");
            if (!artId.isEmpty()) {
                backdropUrl = imageUrl(artId, "t_1080p");
            }
        }

        List<String> devs = new ArrayList<>();
        List<String> pubs = new ArrayList<>();
        JsonNode ic = n.path("involved_companies");
        if (ic.isArray()) {
            for (JsonNode item : ic) {
                String companyName = item.path("company").path("name").asText("");
                if (companyName.isEmpty()) continue;
                if (item.path("developer").asBoolean(false) && !devs.contains(companyName)) {
                    devs.add(companyName);
                }
                if (item.path("publisher").asBoolean(false) && !pubs.contains(companyName)) {
                    pubs.add(companyName);
                }
            }
        }

        List<GameDetailDto.TrailerDto> trailers = new ArrayList<>();
        JsonNode videos = n.path("videos");
        if (videos.isArray()) {
            for (JsonNode v : videos) {
                String vid = v.path("video_id").asText("");
                if (!vid.isEmpty()) {
                    trailers.add(new GameDetailDto.TrailerDto(v.path("name").asText("Trailer"), vid));
                }
            }
        }

        String website = "";
        JsonNode sites = n.path("websites");
        if (sites.isArray()) {
            for (JsonNode s : sites) {
                String url = s.path("url").asText("");
                if (!url.isEmpty()) {
                    website = url;
                    if (s.path("category").asInt(0) == 1) {
                        break;
                    }
                }
            }
        }

        ReleaseInfo rel = parseRelease(n.path("first_release_date"));
        return new GameDetailDto(
            n.path("id").asLong(),
            n.path("name").asText("Untitled"),
            imageUrl(coverHash, "t_cover_big"),
            backdropUrl,
            roundRating(n.path("rating")),
            roundRating(n.path("aggregated_rating")),
            n.hasNonNull("rating_count") ? n.path("rating_count").asInt() : 0,
            rel.isoDate,
            rel.year,
            n.path("summary").asText(""),
            n.path("storyline").asText(""),
            extractNames(n.path("genres"), "name"),
            extractPlatforms(n.path("platforms")),
            devs,
            pubs,
            extractNames(n.path("game_modes"), "name"),
            extractNames(n.path("themes"), "name"),
            screenshots,
            trailers,
            mapSummaryList(n.path("similar_games")),
            website
        );
    }

    private List<FilterOptionDto> mapFilterOptions(JsonNode array) {
        List<FilterOptionDto> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode n : array) {
                String name = n.path("abbreviation").asText("");
                if (name.isEmpty()) {
                    name = n.path("name").asText("");
                }
                if (!name.isEmpty()) {
                    out.add(new FilterOptionDto(n.path("id").asLong(), name, n.path("slug").asText("")));
                }
            }
        }
        return out;
    }

    private static String imageUrl(String imageId, String size) {
        if (imageId == null || imageId.isBlank()) {
            return "";
        }
        return "https://images.igdb.com/igdb/image/upload/" + size + "/" + imageId + ".jpg";
    }

    private static Double roundRating(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        return Math.round(node.asDouble() * 10.0) / 10.0;
    }

    private static List<String> extractNames(JsonNode array, String field) {
        List<String> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode n : array) {
                String val = n.path(field).asText("");
                if (!val.isEmpty() && !out.contains(val)) {
                    out.add(val);
                }
            }
        }
        return out;
    }

    private static List<String> extractPlatforms(JsonNode array) {
        List<String> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode n : array) {
                String abbr = n.path("abbreviation").asText("");
                String val = !abbr.isEmpty() ? abbr : n.path("name").asText("");
                if (!val.isEmpty() && !out.contains(val)) {
                    out.add(val);
                }
            }
        }
        return out;
    }

    private static ReleaseInfo parseRelease(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return new ReleaseInfo("TBA", null);
        }
        LocalDate date = Instant.ofEpochSecond(node.asLong()).atZone(ZoneOffset.UTC).toLocalDate();
        return new ReleaseInfo(DATE_FMT.format(date), date.getYear());
    }

    private record ReleaseInfo(String isoDate, Integer year) {}
}
