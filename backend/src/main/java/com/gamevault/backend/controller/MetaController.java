package com.gamevault.backend.controller;

import com.gamevault.backend.dto.FilterOptionsDto;
import com.gamevault.backend.service.GameService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/meta")
public class MetaController {

    private final GameService gameService;

    public MetaController(GameService gameService) {
        this.gameService = gameService;
    }

    @GetMapping("/filters")
    public FilterOptionsDto filters() {
        return gameService.getFilterOptions();
    }
}
