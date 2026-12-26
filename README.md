<div align="center">

<!-- Minimal vector emblem matching android/app adaptive icon -->
<img src="https://img.shields.io/badge/%F0%9F%8E%AE-GameVault-4F46E5?style=for-the-badge&labelColor=0F172A" alt="GameVault" />

# **GameVault**

### *Discover, explore, and organize every world you play.*

An adaptive, multi-module **Android** video game database app powered by **Kotlin & Jetpack Compose (Material 3)** — paired with an optional **Spring Boot 3.5 (Java 21)** proxy backend for the **IGDB v4 API**.

<p>
  <img src="https://img.shields.io/badge/Kotlin-2.3.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.3" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/AGP-9.0.1-3DDC84?style=flat-square&logo=android&logoColor=white" alt="AGP 9.0.1" />
  <img src="https://img.shields.io/badge/Spring_Boot-3.5.0-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot 3.5" />
  <img src="https://img.shields.io/badge/Java-21_target-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Gradle-9.1.0-02303A?style=flat-square&logo=gradle&logoColor=white" alt="Gradle 9.1" />
  <img src="https://img.shields.io/badge/IGDB-v4_API-9146FF?style=flat-square&logo=twitch&logoColor=white" alt="IGDB v4" />
  <img src="https://img.shields.io/badge/Git-SHA--256-F05032?style=flat-square&logo=git&logoColor=white" alt="Git SHA-256" />
</p>

<p>
  <a href="#-highlights">Highlights</a> •
  <a href="#-architecture">Architecture</a> •
  <a href="#-quick-start">Quick Start</a> •
  <a href="#-themes--adaptive-ui">Themes &amp; UI</a> •
  <a href="#-caching--performance">Caching</a> •
  <a href="#-api-reference">API Reference</a>
</p>

</div>

---

## ✨ Highlights

| | Feature | Details |
| :-: | :--- | :--- |
| ⚡ | **Dual Connection Modes** | Switch live in **Settings** between **On-Device (Standalone)** — zero server needed — and **Spring Boot Proxy** for public/distributed builds. |
| 🎨 | **Light + True AMOLED Dark** | Launches crisp in **Light Mode**, with an optional **true `#000000` AMOLED Dark Mode** using stepped charcoal layers & hairline borders for clear contrast. |
| 📱 | **Phones, Foldables & Tablets** | Edge-to-edge **Material 3** with `WindowSizeClass`: Bottom Bar on phones, Navigation Rail on foldables, and **Two-Pane List–Detail** on tablets. |
| 🗂️ | **Offline Library & Custom Lists** | One-tap **Favorites** plus unlimited **user-created categories** (custom name, color & icon, many-to-many assignments) persisted in **Room**. |
| 🎬 | **Rich Game Details** | Collapsing hero art, critic & user scores, genres/platforms/modes, **fullscreen swipeable screenshot gallery**, YouTube trailer links & similar games. |
| 🔍 | **Smart Search & Filters** | Debounced search, removable recent searches, Genre / Platform / Year / Sort filter bottom sheet, adaptive grids & pagination. |
| 🧪 | **Zero-Blocker Mock Mode** | Runs **100% offline** out of the box with 24 curated games and locally generated SVG covers & screenshots when Twitch credentials aren't set. |

---

## 🏗️ Architecture

GameVault cleanly separates **UI**, **domain**, **data**, **networking**, and **persistence** across **11 Android modules** plus an independent **Spring Boot proxy service**.

```mermaid
flowchart LR
    subgraph Android["Android App — Kotlin + Jetpack Compose (11 Modules)"]
        UI["feature:*\nHome • Explore • Detail • Library • Settings"]
        DATA["core:data\n(Repositories + SWR Cache)"]
        ROOM["core:database\n(Room: Favorites, Categories, Cache)"]
        PROXY_NET["core:network\n(Retrofit + DynamicBaseUrl)"]
        DIRECT_NET["core:network\n(DirectIgdbClient + Rate Limiter)"]
        COIL["Coil Image Cache\n(SVG + 128 MB Disk LRU)"]

        UI --> DATA
        UI --> COIL
        DATA --> ROOM
        DATA -- "PROXY Mode" --> PROXY_NET
        DATA -- "STANDALONE Mode" --> DIRECT_NET
    end

    subgraph Backend["Spring Boot 3.5 Proxy — Java 21 (Port 8095)"]
        CTRL["REST Controllers\n(/api/v1/*)"]
        SVC["GameService +\nCaffeine Cache"]
        AUTH["TwitchTokenService\n(OAuth2 Auto-Refresh)"]
        MOCK["MockGameCatalog +\nSVG Art Generator"]

        CTRL --> SVC
        SVC --> AUTH
        SVC -. "Fallback / Mock Mode" .-> MOCK
    end

    subgraph External["External APIs"]
        TWITCH["Twitch OAuth2\nid.twitch.tv"]
        IGDB["IGDB v4 API\napi.igdb.com/v4"]
    end

    PROXY_NET -- "REST JSON" --> CTRL
    DIRECT_NET -- "Apicalypse POST (≤4 req/s)" --> IGDB
    DIRECT_NET -- "client_credentials" --> TWITCH
    AUTH -- "client_credentials" --> TWITCH
    SVC -- "Apicalypse POST (≤4 req/s)" --> IGDB
```

### Module Map

```text
GameVault/
├── backend/                     # Spring Boot 3.5 + Java 21 + Caffeine Cache (Gradle 9.1)
│   └── src/main/java/com/gamevault/backend/
│       ├── config/              # Properties, Caffeine CacheManager, CORS, RestClient
│       ├── controller/          # Health, Game, Meta, MockArt (SVG), Error Handler
│       ├── dto/                 # Clean typed API contracts (Java records)
│       ├── mock/                # 24-game curated catalog (offline fallback)
│       └── service/             # TwitchTokenService, ApicalypseQueryBuilder, IgdbClient
│
└── android/                     # Kotlin 2.3 + Compose Material 3 (AGP 9.0.1, Gradle 9.1)
    ├── app/                     # AppContainer DI, Coil SVG loader, Adaptive MainActivity
    ├── core/
    │   ├── model/               # Pure Kotlin domain models, enums & UiResult
    │   ├── network/             # Retrofit API, DynamicBaseUrlInterceptor & DirectIgdbClient
    │   ├── database/            # Room DB (favorites, custom categories, cross-refs, cache)
    │   ├── data/                # Offline-first LibraryRepository & SWR GameRepository
    │   └── ui/                  # Light & AMOLED Dark themes, cards, shimmers, bottom sheets
    └── feature/
        ├── home/                # Spotlight hero & Discover carousels
        ├── search/              # Debounced search, recent chips & filter sheet
        ├── detail/              # Hero page, fullscreen pager gallery, trailers, similar games
        ├── library/             # Favorites + custom category CRUD, search & sort
        └── settings/            # Theme, Dynamic Color, On-Device vs Proxy toggle & health ping
```

---

## 🎨 Themes & Adaptive UI

| Screen Class | Navigation | Grid / Content Layout |
| :--- | :--- | :--- |
| **Compact** *(Phones)* | Bottom Navigation Bar | 2-column adaptive grid, full-screen Detail view |
| **Medium** *(Foldables / Small Tablets)* | Navigation Rail | 3–4-column adaptive grid |
| **Expanded** *(Tablets / Landscape)* | Navigation Rail | **Two-Pane List–Detail** view side-by-side |

| Palette | Canvas | Cards | Sheets / Dialogs | Hairline Borders | Accent |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Light** *(Default)* | `#F7F8FC` | `#FFFFFF` | `#EBEDF6` | `#E3E7F1` | `#4F46E5` |
| **AMOLED Dark** | `#000000` | `#14141C` | `#1E1E29` | `#323244` | `#818CF8` |

> Includes optional **Material You Dynamic Color** on Android 12+ — keeping a true `#000000` canvas even when dynamic dark accents are active.

---

## ⚡ Caching & Performance

| Layer | Cached Resource | TTL / Policy |
| :--- | :--- | :--- |
| **Backend (Caffeine)** | Genres & Platforms (`/meta/filters`) | **24 hours** |
| **Backend (Caffeine)** | Twitch OAuth2 Bearer Token | **`expires_in - 5 min`** |
| **Backend (Caffeine)** | Game Details (`/games/{id}`) | **60 minutes** |
| **Backend (Caffeine)** | Discover Feed (`/games/discover`) | **30 minutes** |
| **Backend (Caffeine)** | Normalized Search Queries | **10 minutes** |
| **Android (Room)** | Favorites, Custom Categories & Saved Metadata | **Persistent (Offline)** |
| **Android (Room)** | Last Discover Snapshot & Recent Searches | **Stale-While-Revalidate** |
| **Android (Coil)** | Cover Art, Backdrops & SVGs | **25% RAM + 128 MB Disk LRU** |

---

## 🔌 API Reference *(Spring Boot Proxy — Default Port `8095`)*

| Method | Endpoint | Description |
| :---: | :--- | :--- |
| `GET` | `/api/v1/health` | Status, active mode (`LIVE` / `MOCK`), auth source & Caffeine cache stats |
| `GET` | `/api/v1/games/discover` | Bundled Home feed (*trending, topRated, upcoming, recentlyReleased*) |
| `GET` | `/api/v1/games/search` | Paginated search & filters (`q`, `genreId`, `platformId`, `year`, `sort`, `page`, `size`) |
| `GET` | `/api/v1/games/{id}` | Full details, screenshots, trailers, devs/publishers, modes & similar games |
| `GET` | `/api/v1/meta/filters` | Genres & platforms for filter chips |
| `GET` | `/api/v1/mock-art/{id}/{variant}.svg` | Dynamic gradient SVG covers/screenshots for offline Mock Mode |

---

## 🚀 Quick Start

### Prerequisites
- **JDK 25** (or 21+) — Gradle `9.1.0` wrapper included
- **Android Studio** with Android SDK `36` (`minSdk 26`)
- *(Optional, for Live IGDB)* A free **Twitch Developer App** at [dev.twitch.tv/console](https://dev.twitch.tv/console) (use `https://localhost` as OAuth Redirect URL, category `Application Integration`)

### 1️⃣ Run Android Standalone *(Fastest — No Server Required)*
1. Open `android/` in **Android Studio** and press **Run (▶)**.
2. GameVault starts in **On-Device (Standalone)** mode automatically.
3. To enable **Live IGDB** directly on your personal device, add your credentials to gitignored `android/local.properties` (or set as OS env vars before building):
   ```properties
   TWITCH_CLIENT_ID=<YOUR_TWITCH_CLIENT_ID>
   TWITCH_CLIENT_SECRET=<YOUR_TWITCH_CLIENT_SECRET>
   ```
   > **Security tip:** Use **Spring Proxy** mode if you distribute the APK publicly so `Client-Secret` never ships inside the compiled app.

### 2️⃣ Run the Spring Boot Proxy Backend *(Optional — Port `8095`)*
```powershell
cd backend

# Mock Mode (default — no credentials required)
.\gradlew.bat bootRun

# Or Live IGDB Mode (auto-fetches & refreshes Twitch OAuth2 tokens)
$env:TWITCH_CLIENT_ID = "<YOUR_TWITCH_CLIENT_ID>"
$env:TWITCH_CLIENT_SECRET = "<YOUR_TWITCH_CLIENT_SECRET>"
.\gradlew.bat bootRun
```
Verify in your browser:
- `http://localhost:8095/api/v1/health`
- `http://localhost:8095/api/v1/games/discover`

Then in GameVault → **Settings → Data Source → Spring Proxy**:
- **Emulator:** `http://10.0.2.2:8095/` *(preset chip)*
- **Same Device / Termux:** `http://127.0.0.1:8095/` *(preset chip)*
- **Physical Phone (Wi-Fi):** `http://<YOUR_PC_LAN_IP>:8095/`

### 3️⃣ Build & Run Tests
```powershell
# Spring Boot backend tests
cd backend
.\gradlew.bat test

# Android debug APK + unit tests
cd ../android
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

---

## 🛡️ Security & Repo Notes
- Never commit `.env`, `local.properties`, `*.jks`/`*.keystore`, or `*.apk` files — all are covered by [`.gitignore`](.gitignore).
- This repository uses **Git SHA-256** object hashing. If cloning with an older client, ensure Git 2.42+ is installed.

---

<div align="center">

Built with **Kotlin**, **Jetpack Compose**, **Spring Boot**, and **IGDB v4**  
<sub>Made for gamers who like their libraries clean, fast, and AMOLED-black.</sub>

</div>
