package com.gamevault.backend;

import com.gamevault.backend.service.ApicalypseQueryBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApicalypseQueryBuilderTest {

    @Test
    void searchSanitizesInputAndOmitsSortWithSearch() {
        String q = ApicalypseQueryBuilder.search("Elden\"; drop;", 12L, 6L, 2022, "rating", 1, 15);
        assertTrue(q.contains("search \"Elden drop\""));
        assertTrue(q.contains("genres = (12)"));
        assertTrue(q.contains("platforms = (6)"));
        assertTrue(q.contains("limit 15; offset 15;"));
        assertFalse(q.contains("sort aggregated_rating desc"));
    }

    @Test
    void browseWithoutSearchIncludesSort() {
        String q = ApicalypseQueryBuilder.search("", null, null, null, "rating", 0, 20);
        assertFalse(q.contains("search "));
        assertTrue(q.contains("sort aggregated_rating desc;"));
        assertTrue(q.contains("limit 20; offset 0;"));
    }
}
