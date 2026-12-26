package com.gamevault.backend.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.gamevault.backend.config.IgdbProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Manages Twitch OAuth2 tokens for IGDB v4 without logging or exposing secrets.
 * Supports:
 * 1) Pre-issued Bearer token via IGDB_ACCESS_TOKEN (+ TWITCH_CLIENT_ID)
 * 2) Automatic client_credentials OAuth2 fetch & refresh via TWITCH_CLIENT_ID + TWITCH_CLIENT_SECRET
 */
@Service
public class TwitchTokenService {

    private static final Logger log = LoggerFactory.getLogger(TwitchTokenService.class);
    private static final long REFRESH_BUFFER_SECONDS = 300;

    private final IgdbProperties properties;
    private final RestClient restClient;
    private final ReentrantLock lock = new ReentrantLock();

    private volatile String cachedToken = "";
    private volatile Instant expiresAt = Instant.EPOCH;

    public TwitchTokenService(IgdbProperties properties, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.restClient = restClientBuilder.build();
    }

    public String getAuthSource() {
        if ("mock".equals(properties.mode())) {
            return "mock_forced";
        }
        if (properties.hasClientCredentials()) {
            return "twitch_client_credentials";
        }
        if (properties.hasDirectToken()) {
            return "direct_bearer_token";
        }
        if (!properties.accessToken().isEmpty() && properties.clientId().isEmpty()) {
            return "mock_missing_client_id";
        }
        return "mock_default";
    }

    public String getAccessToken() {
        if (!properties.hasClientCredentials()) {
            if (properties.hasDirectToken()) {
                return properties.accessToken();
            }
            throw new IllegalStateException("Twitch credentials are not configured.");
        }

        Instant now = Instant.now();
        if (!cachedToken.isEmpty() && now.isBefore(expiresAt)) {
            return cachedToken;
        }

        lock.lock();
        try {
            if (!cachedToken.isEmpty() && Instant.now().isBefore(expiresAt)) {
                return cachedToken;
            }
            return fetchNewToken();
        } finally {
            lock.unlock();
        }
    }

    public void invalidateToken() {
        if (properties.hasClientCredentials()) {
            cachedToken = "";
            expiresAt = Instant.EPOCH;
        }
    }

    private String fetchNewToken() {
        String uri = UriComponentsBuilder.fromUriString(properties.tokenUrl())
            .queryParam("client_id", properties.clientId())
            .queryParam("client_secret", properties.clientSecret())
            .queryParam("grant_type", "client_credentials")
            .build()
            .toUriString();

        TwitchTokenResponse response = restClient.post()
            .uri(uri)
            .retrieve()
            .body(TwitchTokenResponse.class);

        if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
            throw new IllegalStateException("Twitch OAuth2 token response was empty.");
        }

        long ttl = Math.max(60, response.expiresIn() - REFRESH_BUFFER_SECONDS);
        this.cachedToken = response.accessToken();
        this.expiresAt = Instant.now().plusSeconds(ttl);
        log.info("Acquired fresh Twitch OAuth2 app token (expires in ~{}s).", response.expiresIn());
        return this.cachedToken;
    }

    private record TwitchTokenResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("expires_in") long expiresIn,
        @JsonProperty("token_type") String tokenType
    ) {}
}
