package com.gamevault.backend.mock;

import com.gamevault.backend.dto.DiscoverResponseDto;
import com.gamevault.backend.dto.FilterOptionDto;
import com.gamevault.backend.dto.FilterOptionsDto;
import com.gamevault.backend.dto.GameDetailDto;
import com.gamevault.backend.dto.GameSummaryDto;
import com.gamevault.backend.dto.PagedResponseDto;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Rich offline catalog used automatically when live IGDB credentials are absent.
 * Cover and screenshot URLs point to MockArtController SVGs so images work 100% offline.
 */
@Component
public class MockGameCatalog {

    public record MockGame(
        long id,
        String title,
        String paletteStart,
        String paletteEnd,
        String accent,
        Double rating,
        Double aggregatedRating,
        int ratingCount,
        String releaseDate,
        int releaseYear,
        boolean upcoming,
        boolean recent,
        boolean trending,
        List<String> genres,
        List<String> platforms,
        List<String> developers,
        List<String> publishers,
        List<String> gameModes,
        List<String> themes,
        String summary,
        String storyline,
        String trailerId,
        List<Integer> similarIds,
        String websiteUrl
    ) {}

    private static final List<FilterOptionDto> GENRES = List.of(
        new FilterOptionDto(12, "RPG", "role-playing-rpg"),
        new FilterOptionDto(31, "Adventure", "adventure"),
        new FilterOptionDto(4, "Action", "action"),
        new FilterOptionDto(5, "Shooter", "shooter"),
        new FilterOptionDto(32, "Indie", "indie"),
        new FilterOptionDto(15, "Strategy", "strategy"),
        new FilterOptionDto(8, "Platform", "platform"),
        new FilterOptionDto(10, "Racing", "racing"),
        new FilterOptionDto(33, "Metroidvania", "metroidvania"),
        new FilterOptionDto(13, "Simulator", "simulator")
    );

    private static final List<FilterOptionDto> PLATFORMS = List.of(
        new FilterOptionDto(6, "PC", "pc"),
        new FilterOptionDto(167, "PS5", "ps5"),
        new FilterOptionDto(169, "Xbox Series X|S", "series-x"),
        new FilterOptionDto(130, "Switch", "switch"),
        new FilterOptionDto(390, "Switch 2", "switch-2")
    );

    private final Map<Long, MockGame> games = new LinkedHashMap<>();

    public MockGameCatalog() {
        List<MockGame> seed = List.of(
            new MockGame(1001, "Elden Ring", "#1B1626", "#4A2C1D", "#F4C26B", 94.8, 96.0, 2410,
                "2022-02-25", 2022, false, false, true,
                List.of("RPG", "Action", "Adventure"), List.of("PC", "PS5", "Xbox Series X|S"),
                List.of("FromSoftware"), List.of("Bandai Namco"), List.of("Single player", "Co-op", "Multiplayer"),
                List.of("Fantasy", "Open world"),
                "Rise, Tarnished, and be guided by grace to brandish the power of the Elden Ring across the Lands Between.",
                "A sweeping open-world action RPG crafted by Hidetaka Miyazaki and George R. R. Martin filled with colossal dungeons and mythic bosses.",
                "E3Huy2cdih0", List.of(1002, 1007, 1012), "https://www.igdb.com/games/elden-ring"),

            new MockGame(1002, "Baldur's Gate 3", "#1A1216", "#5E1E2B", "#F2A65A", 96.1, 96.5, 1980,
                "2023-08-03", 2023, false, false, true,
                List.of("RPG", "Strategy", "Adventure"), List.of("PC", "PS5", "Xbox Series X|S"),
                List.of("Larian Studios"), List.of("Larian Studios"), List.of("Single player", "Co-op"),
                List.of("Fantasy", "Drama"),
                "Gather your party and return to the Forgotten Realms in a tale of fellowship, betrayal, and survival.",
                "Tactical turn-based Dungeons & Dragons mastery with astonishing player freedom and reactive storytelling.",
                "1T22wNvoNiU", List.of(1001, 1005, 1014), "https://www.igdb.com/games/baldurs-gate-3"),

            new MockGame(1003, "Hollow Knight: Silksong", "#2B1018", "#7A1F31", "#FF9A8B", 91.5, 92.0, 620,
                "2026-09-18", 2026, false, true, true,
                List.of("Action", "Metroidvania", "Indie", "Platform"), List.of("PC", "PS5", "Xbox Series X|S", "Switch", "Switch 2"),
                List.of("Team Cherry"), List.of("Team Cherry"), List.of("Single player"),
                List.of("Fantasy", "Mystery"),
                "Play as Hornet, princess-protector of Hallownest, ascending a haunted kingdom ruled by silk and song.",
                "Agile acrobatic combat, intricate handcrafted caverns, and over 150 brand-new foes await in Pharloom.",
                "pFAknD_9U7c", List.of(1008, 1010, 1016), "https://www.igdb.com/games/hollow-knight-silksong"),

            new MockGame(1004, "Grand Theft Auto VI", "#1F1336", "#C84B6E", "#FFD166", null, null, 0,
                "2027-05-26", 2027, true, false, true,
                List.of("Action", "Adventure", "Shooter"), List.of("PS5", "Xbox Series X|S"),
                List.of("Rockstar Games"), List.of("Take-Two Interactive"), List.of("Single player", "Multiplayer"),
                List.of("Open world", "Action"),
                "Return to the neon-soaked streets of Vice City and the sprawling state of Leonida.",
                "Rockstar's most ambitious open-world crime saga follows Lucia and Jason across sunlit beaches, swamps, and high-stakes heists.",
                "QdBZY2fkU-0", List.of(1006, 1009, 1017), "https://www.igdb.com/games/grand-theft-auto-vi"),

            new MockGame(1005, "Cyberpunk 2077: Phantom Liberty", "#0D1A26", "#2A1F4E", "#FCEE09", 89.7, 90.4, 1520,
                "2023-09-26", 2023, false, false, true,
                List.of("RPG", "Shooter", "Action"), List.of("PC", "PS5", "Xbox Series X|S"),
                List.of("CD Projekt Red"), List.of("CD Projekt"), List.of("Single player"),
                List.of("Sci-fi", "Cyberpunk"),
                "An action-packed spy-thriller expansion set in the perilous district of Dogtown.",
                "Navigate political intrigue, cybernetic combat, and high-stakes espionage inside Night City's walled fortress.",
                "sJbexcm4Trk", List.of(1002, 1006, 1014), "https://www.igdb.com/games/cyberpunk-2077"),

            new MockGame(1006, "Red Dead Redemption 2", "#2C120E", "#8B2F1D", "#F5B841", 95.3, 96.0, 2940,
                "2018-10-26", 2018, false, false, false,
                List.of("Action", "Adventure", "Shooter"), List.of("PC", "PS5", "Xbox Series X|S"),
                List.of("Rockstar Games"), List.of("Rockstar Games"), List.of("Single player", "Multiplayer"),
                List.of("Western", "Open world"),
                "America, 1899. Arthur Morgan and the Van der Linde gang are outlaws on the run.",
                "An unforgettable frontier epic celebrated for its living ecosystem, breathtaking vistas, and deeply human storytelling.",
                "gmA6MrX81z4", List.of(1004, 1001, 1017), "https://www.igdb.com/games/red-dead-redemption-2"),

            new MockGame(1007, "Sekiro: Shadows Die Twice", "#161B22", "#3B2834", "#E63946", 90.8, 91.2, 1680,
                "2019-03-22", 2019, false, false, false,
                List.of("Action", "Adventure"), List.of("PC", "PS5", "Xbox Series X|S"),
                List.of("FromSoftware"), List.of("Activision"), List.of("Single player"),
                List.of("Historical", "Stealth"),
                "Carve your own clever path to vengeance in a dark, reimagined late-1500s Sengoku Japan.",
                "Master razor-sharp sword deflects, prosthetic tools, and stealth infiltration as the one-armed wolf.",
                "rXMX4YJ7Lks", List.of(1001, 1012, 1015), "https://www.igdb.com/games/sekiro-shadows-die-twice"),

            new MockGame(1008, "Hades II", "#0E2422", "#2D6A5F", "#80ED99", 92.6, 94.0, 890,
                "2026-06-12", 2026, false, true, true,
                List.of("Action", "Indie", "RPG"), List.of("PC", "Switch", "Switch 2"),
                List.of("Supergiant Games"), List.of("Supergiant Games"), List.of("Single player"),
                List.of("Mythology", "Fantasy"),
                "Battle beyond the Underworld using dark sorcery to take on the Titan of Time.",
                "Play as Melinoe, Princess of the Underworld, wielding Olympian boons and arcane hexes in lightning-fast roguelike runs.",
                "l-iHDj3EwdI", List.of(1003, 1010, 1016), "https://www.igdb.com/games/hades-ii"),

            new MockGame(1009, "Clair Obscur: Expedition 33", "#1A1B2F", "#53415C", "#F0D290", 93.4, 92.8, 760,
                "2026-04-24", 2026, false, true, true,
                List.of("RPG", "Adventure"), List.of("PC", "PS5", "Xbox Series X|S"),
                List.of("Sandfall Interactive"), List.of("Kepler Interactive"), List.of("Single player"),
                List.of("Fantasy", "Drama"),
                "Lead the members of Expedition 33 on a desperate quest to destroy the Paintress before she paints death.",
                "A striking reactive turn-based RPG inspired by Belle Epoque France, blending real-time parries with lush orchestral drama.",
                "ejgW-upPMgk", List.of(1002, 1011, 1014), "https://www.igdb.com/games/clair-obscur-expedition-33"),

            new MockGame(1010, "Celeste", "#161B3B", "#7B3E6B", "#72EFDD", 91.2, 92.5, 1340,
                "2018-01-25", 2018, false, false, false,
                List.of("Platform", "Indie", "Adventure"), List.of("PC", "PS5", "Xbox Series X|S", "Switch"),
                List.of("Maddy Makes Games"), List.of("Maddy Makes Games"), List.of("Single player"),
                List.of("Drama"),
                "Help Madeline survive her inner demons on her journey to the top of Celeste Mountain.",
                "Tight, forgiving precision platforming paired with a heartfelt story and an iconic synth soundtrack.",
                "70d9irlxiB4", List.of(1003, 1008, 1016), "https://www.igdb.com/games/celeste"),

            new MockGame(1011, "Metaphor: ReFantazio", "#1F1D2B", "#4B5D8C", "#F7B801", 91.9, 93.1, 610,
                "2024-10-11", 2024, false, false, false,
                List.of("RPG", "Strategy", "Adventure"), List.of("PC", "PS5", "Xbox Series X|S"),
                List.of("Studio Zero"), List.of("Atlus"), List.of("Single player"),
                List.of("Fantasy", "Political"),
                "Enter a high-fantasy kingdom where your destiny is decided in a royal tournament for the throne.",
                "From the creators of Persona 3–5, combining calendar-driven social bonds with dynamic hybrid turn-based combat.",
                "5fN_8x9y2M4", List.of(1009, 1002, 1014), "https://www.igdb.com/games/metaphor-refantazio"),

            new MockGame(1012, "God of War Ragnarök", "#0E1C2F", "#2D527A", "#90E0EF", 92.1, 93.5, 1790,
                "2022-11-09", 2022, false, false, false,
                List.of("Action", "Adventure", "RPG"), List.of("PC", "PS5"),
                List.of("Santa Monica Studio"), List.of("Sony Interactive Entertainment"), List.of("Single player"),
                List.of("Mythology", "Fantasy"),
                "Kratos and Atreus journey through the Nine Realms as Fimbulwinter draws toward Ragnarök.",
                "Emotional father-son storytelling elevated by visceral Leviathan Axe and Blades of Chaos combat.",
                "EE-4GvjKcfs", List.of(1001, 1007, 1015), "https://www.igdb.com/games/god-of-war-ragnarok"),

            new MockGame(1013, "Forza Horizon 6", "#102338", "#E06D53", "#FFE066", null, null, 0,
                "2027-02-14", 2027, true, false, true,
                List.of("Racing", "Simulator"), List.of("PC", "Xbox Series X|S", "PS5"),
                List.of("Playground Games"), List.of("Xbox Game Studios"), List.of("Single player", "Multiplayer", "Co-op"),
                List.of("Open world"),
                "Explore sweeping mountain passes, neon highways, and coastal circuits in the next Horizon Festival.",
                "Hundreds of finely tuned cars, dynamic seasonal weather, and seamless online convoys.",
                "FYH9n37B7Yw", List.of(1018, 1020), "https://www.igdb.com/games/forza-horizon"),

            new MockGame(1014, "The Witcher 3: Wild Hunt", "#14181F", "#38464E", "#E9C46A", 94.3, 93.0, 3200,
                "2015-05-19", 2015, false, false, false,
                List.of("RPG", "Adventure", "Action"), List.of("PC", "PS5", "Xbox Series X|S", "Switch"),
                List.of("CD Projekt Red"), List.of("CD Projekt"), List.of("Single player"),
                List.of("Fantasy", "Open world"),
                "Become Geralt of Rivia, a professional monster slayer searching for the Child of Prophecy.",
                "Morally complex quests, rich folklore, and unforgettable characters across war-torn Northern Realms.",
                "c0i88t0Kacs", List.of(1001, 1002, 1005), "https://www.igdb.com/games/the-witcher-3-wild-hunt"),

            new MockGame(1015, "Ghost of Yōtei", "#1A1418", "#6C3428", "#F7E1D7", 89.2, 90.0, 510,
                "2026-10-02", 2026, false, true, true,
                List.of("Action", "Adventure"), List.of("PS5"),
                List.of("Sucker Punch Productions"), List.of("Sony Interactive Entertainment"), List.of("Single player"),
                List.of("Historical", "Open world"),
                "A bold new samurai tale set in the wild untamed frontier surrounding Mount Yōtei in 1603.",
                "Master cinematic katana duels, windswept exploration, and a haunting revenge story led by Atsu.",
                "7z7kE9I1a9w", List.of(1007, 1012, 1001), "https://www.igdb.com/games/ghost-of-yotei"),

            new MockGame(1016, "Astro Bot", "#0D245E", "#2374AB", "#FFD400", 93.8, 94.5, 720,
                "2024-09-06", 2024, false, false, false,
                List.of("Platform", "Adventure"), List.of("PS5"),
                List.of("Team Asobi"), List.of("Sony Interactive Entertainment"), List.of("Single player"),
                List.of("Sci-fi", "Comedy"),
                "Set off on a joyous galactic rescue mission across more than 50 imaginative planets.",
                "A pure celebration of playful level design, inventive DualSense haptics, and infectious charm.",
                "wHMNQzCY_9s", List.of(1010, 1003), "https://www.igdb.com/games/astro-bot"),

            new MockGame(1017, "Death Stranding 2: On the Beach", "#121C24", "#3E515E", "#E07A5F", 90.4, 91.0, 480,
                "2026-08-21", 2026, false, true, false,
                List.of("Action", "Adventure"), List.of("PS5", "PC"),
                List.of("Kojima Productions"), List.of("Sony Interactive Entertainment"), List.of("Single player"),
                List.of("Sci-fi", "Mystery"),
                "Sam Porter Bridges embarks on a new journey beyond the UCA to save humanity from extinction.",
                "Surreal sci-fi cinematography, collaborative asynchronous structures, and hauntingly serene landscapes.",
                "6cs-A1r5Mks", List.of(1006, 1015, 1004), "https://www.igdb.com/games/death-stranding-2"),

            new MockGame(1018, "Civilization VII", "#1D241C", "#546A46", "#E6B86A", 86.5, 84.0, 430,
                "2025-02-11", 2025, false, true, false,
                List.of("Strategy", "Simulator"), List.of("PC", "PS5", "Xbox Series X|S", "Switch", "Switch 2"),
                List.of("Firaxis Games"), List.of("2K"), List.of("Single player", "Multiplayer"),
                List.of("Historical"),
                "Build an empire to stand the test of time across evolving Ages of human history.",
                "Streamlined turns, richly animated cities, and distinct leader-civilization pairings open fresh strategies.",
                "w4kE9D8m1Q0", List.of(1002, 1011), "https://www.igdb.com/games/sid-meiers-civilization-vii"),

            new MockGame(1019, "DOOM: The Dark Ages", "#1D1010", "#5C1B1B", "#FF6B35", 88.9, 89.5, 540,
                "2025-05-15", 2025, false, true, true,
                List.of("Shooter", "Action"), List.of("PC", "PS5", "Xbox Series X|S"),
                List.of("id Software"), List.of("Bethesda Softworks"), List.of("Single player"),
                List.of("Sci-fi", "Fantasy"),
                "Witness the medieval origins of the Doom Slayer's fury armed with the Shield Saw and Flail.",
                "Heavy metal power-fantasy FPS action featuring towering Atlan mechs and winged dragon assaults.",
                "4tk8lkmYGWQ", List.of(1007, 1012, 1005), "https://www.igdb.com/games/doom-the-dark-ages"),

            new MockGame(1020, "Fable", "#13291E", "#3B6B4D", "#F4D35E", null, null, 0,
                "2027-03-19", 2027, true, false, false,
                List.of("RPG", "Action", "Adventure"), List.of("PC", "Xbox Series X|S"),
                List.of("Playground Games"), List.of("Xbox Game Studios"), List.of("Single player"),
                List.of("Fantasy", "Comedy"),
                "A witty fairytale reimagining of Albion where every heroic choice shapes your legend.",
                "Lush British humor, nimble swordplay, and whimsical creatures return for a new generation.",
                "PEQRwpB1wJ0", List.of(1014, 1001, 1009), "https://www.igdb.com/games/fable"),

            new MockGame(1021, "The Witcher IV", "#101722", "#3A4E5C", "#8ECAE6", null, null, 0,
                "2027-11-12", 2027, true, false, true,
                List.of("RPG", "Action", "Adventure"), List.of("PC", "PS5", "Xbox Series X|S"),
                List.of("CD Projekt Red"), List.of("CD Projekt"), List.of("Single player"),
                List.of("Fantasy", "Open world"),
                "Step into Ciri's boots as a new Witcher saga begins across uncharted northern kingdoms.",
                "Built on Unreal Engine 5 with a fresh alchemy, magic, and monster-hunting contract system.",
                "54dabgZJ5YA", List.of(1014, 1001, 1009), "https://www.igdb.com/games/the-witcher-iv"),

            new MockGame(1022, "Outer Wilds", "#0C1821", "#274C77", "#F28F3B", 93.1, 88.7, 1180,
                "2019-05-28", 2019, false, false, false,
                List.of("Adventure", "Indie"), List.of("PC", "PS5", "Xbox Series X|S", "Switch"),
                List.of("Mobius Digital"), List.of("Annapurna Interactive"), List.of("Single player"),
                List.of("Sci-fi", "Mystery"),
                "Explore a handcrafted solar system trapped in an endless 22-minute time loop.",
                "Pure curiosity-driven discovery where knowledge itself is your only progression.",
                "ZKJUMMCJvGM", List.of(1010, 1017, 1009), "https://www.igdb.com/games/outer-wilds"),

            new MockGame(1023, "Slay the Spire 2", "#171429", "#3B285A", "#C77DFF", null, null, 0,
                "2027-01-22", 2027, true, false, false,
                List.of("Indie", "Strategy"), List.of("PC"),
                List.of("Mega Crit"), List.of("Mega Crit"), List.of("Single player"),
                List.of("Fantasy"),
                "The iconic roguelike deckbuilder returns with new characters, relics, and perilous Spire acts.",
                "Craft razor-sharp card synergies and outsmart ever-shifting bosses on an endlessly replayable climb.",
                "PWQ9d7x8a6o", List.of(1008, 1018), "https://www.igdb.com/games/slay-the-spire-2"),

            new MockGame(1024, "Monster Hunter Wilds", "#241911", "#6F4E37", "#F6BD60", 88.1, 89.2, 640,
                "2025-02-28", 2025, false, true, true,
                List.of("Action", "RPG", "Adventure"), List.of("PC", "PS5", "Xbox Series X|S"),
                List.of("Capcom"), List.of("Capcom"), List.of("Single player", "Co-op", "Multiplayer"),
                List.of("Fantasy", "Open world"),
                "Track colossal beasts across dynamic weather-shifting biomes of the Forbidden Lands.",
                "Seamless mounts, weapon-swapping mid-hunt, and living ecosystems create thrilling cooperative hunts.",
                "a_w8N3P9m2Q", List.of(1001, 1015, 1012), "https://www.igdb.com/games/monster-hunter-wilds")
        );

        for (MockGame g : seed) {
            games.put(g.id, g);
        }
    }

    public Optional<MockGame> getRaw(long id) {
        return Optional.ofNullable(games.get(id));
    }

    public DiscoverResponseDto discover(String baseUrl) {
        List<MockGame> all = new ArrayList<>(games.values());
        List<GameSummaryDto> trending = all.stream()
            .filter(MockGame::trending)
            .map(g -> toSummary(g, baseUrl))
            .toList();
        List<GameSummaryDto> topRated = all.stream()
            .filter(g -> g.aggregatedRating != null)
            .sorted(Comparator.comparingDouble(MockGame::aggregatedRating).reversed())
            .limit(10)
            .map(g -> toSummary(g, baseUrl))
            .toList();
        List<GameSummaryDto> upcoming = all.stream()
            .filter(MockGame::upcoming)
            .sorted(Comparator.comparing(MockGame::releaseDate))
            .map(g -> toSummary(g, baseUrl))
            .toList();
        List<GameSummaryDto> recent = all.stream()
            .filter(MockGame::recent)
            .sorted(Comparator.comparing(MockGame::releaseDate).reversed())
            .map(g -> toSummary(g, baseUrl))
            .toList();
        return new DiscoverResponseDto("MOCK", trending, topRated, upcoming, recent);
    }

    public PagedResponseDto<GameSummaryDto> search(
        String query,
        Long genreId,
        Long platformId,
        Integer year,
        String sort,
        int page,
        int size,
        String baseUrl
    ) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String genreName = genreId == null ? null : GENRES.stream()
            .filter(g -> g.id() == genreId).map(FilterOptionDto::name).findFirst().orElse(null);
        String platformName = platformId == null ? null : PLATFORMS.stream()
            .filter(p -> p.id() == platformId).map(FilterOptionDto::name).findFirst().orElse(null);

        List<MockGame> filtered = games.values().stream()
            .filter(g -> q.isEmpty()
                || g.title.toLowerCase(Locale.ROOT).contains(q)
                || g.summary.toLowerCase(Locale.ROOT).contains(q)
                || g.genres.stream().anyMatch(gn -> gn.toLowerCase(Locale.ROOT).contains(q)))
            .filter(g -> genreName == null || g.genres.stream().anyMatch(gn -> gn.equalsIgnoreCase(genreName)))
            .filter(g -> platformName == null || g.platforms.stream().anyMatch(pl -> pl.equalsIgnoreCase(platformName)))
            .filter(g -> year == null || g.releaseYear == year)
            .sorted(comparatorFor(sort))
            .toList();

        int safeSize = Math.max(1, Math.min(size, 50));
        int safePage = Math.max(0, page);
        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());
        List<GameSummaryDto> slice = filtered.subList(from, to).stream()
            .map(g -> toSummary(g, baseUrl))
            .toList();
        return new PagedResponseDto<>(slice, safePage, safeSize, filtered.size(), to < filtered.size());
    }

    public Optional<GameDetailDto> detail(long id, String baseUrl) {
        MockGame g = games.get(id);
        if (g == null) {
            return Optional.empty();
        }
        String artBase = baseUrl + "/api/v1/mock-art/" + g.id;
        List<String> screenshots = List.of(
            artBase + "/shot1.svg",
            artBase + "/shot2.svg",
            artBase + "/shot3.svg"
        );
        List<GameDetailDto.TrailerDto> trailers = g.trailerId == null || g.trailerId.isBlank()
            ? List.of()
            : List.of(new GameDetailDto.TrailerDto("Official Trailer", g.trailerId));
        List<GameSummaryDto> similar = g.similarIds.stream()
            .map(sid -> games.get(sid.longValue()))
            .filter(x -> x != null)
            .map(x -> toSummary(x, baseUrl))
            .toList();

        return Optional.of(new GameDetailDto(
            g.id,
            g.title,
            artBase + "/cover.svg",
            artBase + "/backdrop.svg",
            g.rating,
            g.aggregatedRating,
            g.ratingCount,
            g.releaseDate,
            g.releaseYear,
            g.summary,
            g.storyline,
            g.genres,
            g.platforms,
            g.developers,
            g.publishers,
            g.gameModes,
            g.themes,
            screenshots,
            trailers,
            similar,
            g.websiteUrl
        ));
    }

    public FilterOptionsDto filters() {
        return new FilterOptionsDto(GENRES, PLATFORMS);
    }

    private GameSummaryDto toSummary(MockGame g, String baseUrl) {
        return new GameSummaryDto(
            g.id,
            g.title,
            baseUrl + "/api/v1/mock-art/" + g.id + "/cover.svg",
            g.rating,
            g.aggregatedRating,
            g.releaseDate,
            g.releaseYear,
            g.genres,
            g.platforms,
            g.summary
        );
    }

    private Comparator<MockGame> comparatorFor(String sort) {
        if (sort == null) {
            return Comparator.comparingInt(MockGame::ratingCount).reversed();
        }
        return switch (sort.trim().toLowerCase(Locale.ROOT)) {
            case "rating" -> Comparator.comparingDouble((MockGame g) -> g.aggregatedRating != null ? g.aggregatedRating : -1.0).reversed();
            case "newest", "release_desc" -> Comparator.comparing(MockGame::releaseDate).reversed();
            case "oldest", "release_asc" -> Comparator.comparing(MockGame::releaseDate);
            case "title", "name" -> Comparator.comparing(MockGame::title, String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparingInt(MockGame::ratingCount).reversed();
        };
    }
}
