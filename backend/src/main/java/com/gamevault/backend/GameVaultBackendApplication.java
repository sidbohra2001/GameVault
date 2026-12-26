package com.gamevault.backend;

import com.gamevault.backend.config.CacheProperties;
import com.gamevault.backend.config.IgdbProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
@EnableConfigurationProperties({IgdbProperties.class, CacheProperties.class})
public class GameVaultBackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(GameVaultBackendApplication.class, args);
    }
}
