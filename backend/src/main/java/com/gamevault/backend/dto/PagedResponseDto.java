package com.gamevault.backend.dto;

import java.util.List;

public record PagedResponseDto<T>(
    List<T> items,
    int page,
    int size,
    int totalItems,
    boolean hasNext
) {}
