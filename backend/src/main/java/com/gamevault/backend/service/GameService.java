package com.gamevault.backend.service;

import com.gamevault.backend.config.AppConfig;
import com.gamevault.backend.config.IgdbProperties;
import com.gamevault.backend.dto.DiscoverResponseDto;
import com.gamevault.backend.dto.FilterOptionsDto;
import com.gamevault.backend.dto.GameDetailDto;
import com.gamevault.backend.dto.GameSummaryDto;
import com.gamevault.backend.dto.PagedResponseDto;
import com.gamevault.backend.mock.MockGameCatalog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class GameService {

    private static final Logger log = LoggerFactory.getLogger(GameService.class);

    private final IgdbProperties properties;
    private final IgdbClient igdbClient;
    private final MockGameCatalog mockCatalog;

    public GameService(IgdbProperties properties, IgdbClient igdbClient, MockGameCatalog mockCatalog) {
        this.properties = properties;
        this.igdbClient = igdbClient;
        this.mockCatalog = mockCatalog;
    }

    public String getActiveMode() {
        return properties.isLiveConfigured() ? "LIVE" : "MOCK";
    }

    @Cacheable(cacheNames = AppConfig.CACHE_DISCOVER, key = "#baseUrl + ':' + #root.target.activeMode")
    public DiscoverResponseDto getDiscoverFeed(String baseUrl) {
        if (!properties.isLiveConfigured()) {
            return mockCatalog.discover(baseUrl);
        }
        try {
            List<GameSummaryDto> trending = igdbClient.queryGames(ApicalypseQueryBuilder.trending(12));
            List<GameSummaryDto> topRated = igdbClient.queryGames(ApicalypseQueryBuilder.topRated(12));
            List<GameSummaryDto> upcoming = igdbClient.queryGames(ApicalypseQueryBuilder.upcoming(12));
            List<GameSummaryDto> recent = igdbClient.queryGames(ApicalypseQueryBuilder.recentlyReleased(12));
            return new DiscoverResponseDto("LIVE", trending, topRated, upcoming, recent);
        } catch (Exception ex) {
            log.warn("Live IGDB discover failed ({}); serving mock fallback.", ex.getClass().getSimpleName());
            return mockCatalog.discover(baseUrl);
        }
    }

    @Cacheable(
        cacheNames = AppConfig.CACHE_SEARCH,
        key = "(#query == null ? '' : #query.trim().toLowerCase()) + '|' + #genreId + '|' + #platformId + '|' + #year + '|' + #sort + '|' + #page + '|' + #size + '|' + #baseUrl"
    )
    public PagedResponseDto<GameSummaryDto> searchGames(
        String query,
        Long genreId,
        Long platformId,
        Integer year,
        String sort,
        int page,
        int size,
        String baseUrl
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        if (!properties.isLiveConfigured()) {
            return mockCatalog.search(query, genreId, platformId, year, sort, safePage, safeSize, baseUrl);
        }
        try {
            // Request one extra item to accurately determine hasNext
            String body = ApicalypseQueryBuilder.search(query, genreId, platformId, year, sort, safePage, safeSize);
            List<GameSummaryDto> items = igdbClient.queryGames(body);
            boolean hasNext = items.size() >= safeSize;
            return new PagedResponseDto<>(items, safePage, safeSize, (safePage * safeSize) + items.size() + (hasNext ? 1 : 0), hasNext);
        } catch (Exception ex) {
            log.warn("Live IGDB search failed ({}); serving mock fallback.", ex.getClass().getSimpleName());
            return mockCatalog.search(query, genreId, platformId, year, sort, safePage, safeSize, baseUrl);
        }
    }

    @Cacheable(cacheNames = AppConfig.CACHE_GAME_DETAILS, key = "#id + '|' + #baseUrl", unless = "#result == null")
    public GameDetailDto getGameDetail(long id, String baseUrl) {
        if (!properties.isLiveConfigured()) {
            return mockCatalog.detail(id, baseUrl).orElse(null);
        }
        try {
            Optional<GameDetailDto> live = igdbClient.queryGameDetail(id);
            return live.orElseGet(() -> mockCatalog.detail(id, baseUrl).orElse(null));
        } catch (Exception ex) {
            log.warn("Live IGDB detail({}) failed ({}); serving mock fallback.", id, ex.getClass().getSimpleName());
            return mockCatalog.detail(id, baseUrl).orElse(null);
        }
    }

    @Cacheable(cacheNames = AppConfig.CACHE_META_FILTERS, key = "#root.target.activeMode")
    public FilterOptionsDto getFilterOptions() {
        if (!properties.isLiveConfigured()) {
            return mockCatalog.filters();
        }
        try {
            return new FilterOptionsDto(igdbClient.queryGenres(), igdbClient.queryPlatforms());
        } catch (Exception ex) {
            log.warn("Live IGDB filters failed ({}); serving mock fallback.", ex.getClass().getSimpleName());
            return mockCatalog.filters();
        }
    }
}
