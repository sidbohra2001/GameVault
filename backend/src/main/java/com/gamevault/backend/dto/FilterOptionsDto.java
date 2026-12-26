package com.gamevault.backend.dto;

import java.util.List;

public record FilterOptionsDto(
    List<FilterOptionDto> genres,
    List<FilterOptionDto> platforms
) {}
