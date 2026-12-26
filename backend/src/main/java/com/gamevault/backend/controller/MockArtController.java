package com.gamevault.backend.controller;

import com.gamevault.backend.mock.MockGameCatalog;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Generates clean, minimalist gradient SVG cover & screenshot artwork for Mock Mode
 * so the Android app looks sharp even completely offline.
 */
@RestController
@RequestMapping("/api/v1/mock-art")
public class MockArtController {

    private final MockGameCatalog catalog;

    public MockArtController(MockGameCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping(value = "/{id}/{variant}.svg", produces = "image/svg+xml")
    public ResponseEntity<String> art(@PathVariable long id, @PathVariable String variant) {
        return catalog.getRaw(id)
            .map(g -> ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic())
                .contentType(MediaType.valueOf("image/svg+xml"))
                .body(renderSvg(g, variant)))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private String renderSvg(MockGameCatalog.MockGame g, String variant) {
        boolean portrait = "cover".equalsIgnoreCase(variant);
        int w = portrait ? 480 : 1280;
        int h = portrait ? 640 : 720;
        String safeTitle = escapeXml(g.title());
        String genre = g.genres().isEmpty() ? "GAME" : escapeXml(g.genres().get(0).toUpperCase());
        String subtitle = switch (variant.toLowerCase()) {
            case "shot1" -> "Gameplay Showcase";
            case "shot2" -> "World & Atmosphere";
            case "shot3" -> "Combat & Exploration";
            case "backdrop" -> g.releaseYear() + "  •  " + genre;
            default -> g.releaseYear() + "  •  " + genre;
        };
        String angleX2 = variant.equalsIgnoreCase("shot2") ? "0%" : "100%";
        String angleY2 = variant.equalsIgnoreCase("shot3") ? "50%" : "100%";
        int titleSize = portrait ? 42 : 68;
        int titleY = portrait ? 520 : 540;
        int padX = portrait ? 38 : 72;

        return """
            <svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d" viewBox="0 0 %d %d">
              <defs>
                <linearGradient id="bg" x1="0%%" y1="0%%" x2="%s" y2="%s">
                  <stop offset="0%%" stop-color="%s"/>
                  <stop offset="100%%" stop-color="%s"/>
                </linearGradient>
                <radialGradient id="glow" cx="78%%" cy="24%%" r="55%%">
                  <stop offset="0%%" stop-color="%s" stop-opacity="0.42"/>
                  <stop offset="100%%" stop-color="%s" stop-opacity="0"/>
                </radialGradient>
                <linearGradient id="fade" x1="0%%" y1="45%%" x2="0%%" y2="100%%">
                  <stop offset="0%%" stop-color="#05050A" stop-opacity="0"/>
                  <stop offset="100%%" stop-color="#05050A" stop-opacity="0.88"/>
                </linearGradient>
              </defs>
              <rect width="%d" height="%d" fill="url(#bg)"/>
              <rect width="%d" height="%d" fill="url(#glow)"/>
              <circle cx="%d" cy="%d" r="%d" fill="none" stroke="%s" stroke-opacity="0.22" stroke-width="2"/>
              <circle cx="%d" cy="%d" r="%d" fill="none" stroke="%s" stroke-opacity="0.14" stroke-width="1.5"/>
              <rect width="%d" height="%d" fill="url(#fade)"/>
              <rect x="%d" y="%d" width="54" height="5" rx="2.5" fill="%s"/>
              <text x="%d" y="%d" fill="#FFFFFF" font-family="system-ui,Segoe UI,Arial,sans-serif" font-size="%d" font-weight="800" letter-spacing="-0.5">%s</text>
              <text x="%d" y="%d" fill="#E4E4F0" fill-opacity="0.82" font-family="system-ui,Segoe UI,Arial,sans-serif" font-size="%d" font-weight="600" letter-spacing="1.2">%s</text>
            </svg>
            """.formatted(
            w, h, w, h,
            angleX2, angleY2, g.paletteStart(), g.paletteEnd(),
            g.accent(), g.accent(),
            w, h, w, h,
            (int) (w * 0.78), (int) (h * 0.25), (int) (Math.min(w, h) * 0.24), g.accent(),
            (int) (w * 0.78), (int) (h * 0.25), (int) (Math.min(w, h) * 0.36), g.accent(),
            w, h,
            padX, titleY - (portrait ? 66 : 92), g.accent(),
            padX, titleY, titleSize, truncate(safeTitle, portrait ? 18 : 30),
            padX, titleY + (portrait ? 38 : 48), portrait ? 16 : 22, escapeXml(subtitle.toUpperCase())
        );
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;");
    }
}
