package com.gamevault.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GameVaultApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthReportsMockModeByDefault() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ok"))
            .andExpect(jsonPath("$.mode").value("MOCK"));
    }

    @Test
    void discoverReturnsAllFourSections() throws Exception {
        mockMvc.perform(get("/api/v1/games/discover"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.trending[0].title").exists())
            .andExpect(jsonPath("$.topRated[0].title").exists())
            .andExpect(jsonPath("$.upcoming[0].title").exists())
            .andExpect(jsonPath("$.recentlyReleased[0].title").exists());
    }

    @Test
    void searchFiltersAndPaginates() throws Exception {
        mockMvc.perform(get("/api/v1/games/search").param("q", "elden"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].title").value("Elden Ring"));
    }

    @Test
    void detailAndMockArtWork() throws Exception {
        mockMvc.perform(get("/api/v1/games/1001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("Elden Ring"))
            .andExpect(jsonPath("$.screenshots[0]").exists());

        mockMvc.perform(get("/api/v1/mock-art/1001/cover.svg"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("image/svg+xml"));

        mockMvc.perform(get("/api/v1/games/999999"))
            .andExpect(status().isNotFound());
    }

    @Test
    void metaFiltersReturnGenresAndPlatforms() throws Exception {
        mockMvc.perform(get("/api/v1/meta/filters"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.genres[0].name").exists())
            .andExpect(jsonPath("$.platforms[0].name").exists());
    }
}
