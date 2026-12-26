package com.gamevault.backend.controller;

import com.gamevault.backend.dto.DiscoverResponseDto;
import com.gamevault.backend.dto.GameDetailDto;
import com.gamevault.backend.dto.GameSummaryDto;
import com.gamevault.backend.dto.PagedResponseDto;
import com.gamevault.backend.service.GameService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/games")
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @GetMapping("/discover")
    public DiscoverResponseDto discover(HttpServletRequest request) {
        return gameService.getDiscoverFeed(resolveBaseUrl(request));
    }

    @GetMapping("/search")
    public PagedResponseDto<GameSummaryDto> search(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) Long genreId,
        @RequestParam(required = false) Long platformId,
        @RequestParam(required = false) Integer year,
        @RequestParam(required = false, defaultValue = "popular") String sort,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        HttpServletRequest request
    ) {
        return gameService.searchGames(q, genreId, platformId, year, sort, page, size, resolveBaseUrl(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<GameDetailDto> detail(@PathVariable long id, HttpServletRequest request) {
        GameDetailDto detail = gameService.getGameDetail(id, resolveBaseUrl(request));
        return detail != null ? ResponseEntity.ok(detail) : ResponseEntity.notFound().build();
    }

    private String resolveBaseUrl(HttpServletRequest request) {
        return ServletUriComponentsBuilder.fromRequestUri(request)
            .replacePath(request.getContextPath())
            .replaceQuery(null)
            .build()
            .toUriString();
    }
}
