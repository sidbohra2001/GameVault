package com.gamevault.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gamevault.igdb")
public record IgdbProperties(
    String mode,
    String clientId,
    String clientSecret,
    String accessToken,
    String apiBaseUrl,
    String tokenUrl,
    int rateLimitPerSecond
) {
    public IgdbProperties {
        mode = mode == null || mode.isBlank() ? "auto" : mode.trim().toLowerCase();
        clientId = clientId == null ? "" : clientId.trim();
        clientSecret = clientSecret == null ? "" : clientSecret.trim();
        accessToken = accessToken == null ? "" : accessToken.trim();
        apiBaseUrl = apiBaseUrl == null || apiBaseUrl.isBlank() ? "https://api.igdb.com/v4" : apiBaseUrl.replaceAll("/+$", "");
        tokenUrl = tokenUrl == null || tokenUrl.isBlank() ? "https://id.twitch.tv/oauth2/token" : tokenUrl.trim();
        rateLimitPerSecond = Math.max(1, Math.min(rateLimitPerSecond <= 0 ? 4 : rateLimitPerSecond, 4));
    }

    public boolean hasDirectToken() {
        return !clientId.isEmpty() && !accessToken.isEmpty();
    }

    public boolean hasClientCredentials() {
        return !clientId.isEmpty() && !clientSecret.isEmpty();
    }

    public boolean isLiveConfigured() {
        if ("mock".equals(mode)) {
            return false;
        }
        return hasDirectToken() || hasClientCredentials();
    }
}
