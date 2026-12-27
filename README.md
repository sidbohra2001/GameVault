<div align="center">

<img src="https://img.shields.io/badge/%F0%9F%8E%AE-GameVault-4F46E5?style=for-the-badge&labelColor=0F172A" alt="GameVault" />

# **GameVault**

### *Discover, price-track, sync, and organize every world you play.*

A sleek, **100% standalone**, multi-module **Android** video game database app built with **Kotlin & Jetpack Compose (Material 3)** — powered directly by **IGDB v4**, **Valve's Steam Store & Web APIs**, **Epic Games Store**, **CheapShark**, and **hardware-backed local encryption**.

<p>
  <img src="https://img.shields.io/badge/Kotlin-2.3.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.3" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/AGP-9.0.1-3DDC84?style=flat-square&logo=android&logoColor=white" alt="AGP 9.0.1" />
  <img src="https://img.shields.io/badge/Gradle-9.1.0-02303A?style=flat-square&logo=gradle&logoColor=white" alt="Gradle 9.1" />
  <img src="https://img.shields.io/badge/Room-2.8.0-0F766E?style=flat-square" alt="Room 2.8" />
  <img src="https://img.shields.io/badge/IGDB-v4_API-9146FF?style=flat-square&logo=twitch&logoColor=white" alt="IGDB v4" />
  <img src="https://img.shields.io/badge/Steam-Store_%26_Web_API-1B2838?style=flat-square&logo=steam&logoColor=66C0F4" alt="Steam API" />
  <img src="https://img.shields.io/badge/Security-AES--256--GCM-16A34A?style=flat-square&logo=android&logoColor=white" alt="Android Keystore AES-256-GCM" />
</p>

<p>
  <a href="#-highlights">Highlights</a> •
  <a href="#-architecture">Architecture</a> •
  <a href="#-setup-flows">Setup Flows</a> •
  <a href="#-pricing--history-graph">Pricing</a> •
  <a href="#-themes--adaptive-ui">Themes &amp; UI</a> •
  <a href="#-quick-start">Quick Start</a>
</p>

</div>

---

## ✨ Highlights

| | Feature | Details |
| :-: | :--- | :--- |
| 🚀 | **Zero External Server** | Completely standalone mobile app — talks directly to **Twitch/IGDB**, **Steam**, **Epic**, **CheapShark**, and **FX rates** over **HTTPS** with no backend to host. |
| 🔐 | **Encrypted On-Device Keys** | Seals your **Twitch Client-ID/Secret** and **Steam Web API Key** locally using hardware-backed **Android Keystore (AES-256-GCM)**, excluded from cloud backups and device transfers. |
| 🧭 | **Isolated Setup Browser** | Ephemeral in-app WebView for **Twitch** & **Steam** developer portals (prevents native app hijacking), with device-aware **Mobile/Desktop** toggle, **one-tap clipboard capture chips** that auto-clear the clipboard, and full session wipe on close. |
| 🏷️ | **Steam-First Hybrid Pricing** | Exact server-native regional Steam prices (`INR`, `USD`, `EUR`, `GBP`, …) & **Free to Play** detection first, quietly enriched on detail open with **CheapShark** all-time lows & multi-store comparison. |
| 📈 | **Interactive Price History** | Tap-to-inspect **Canvas** line chart with Y-axis labels, regional **Retail** reference line, **daily minimum** Room snapshots (only recorded when price changes from the previous day), and direct **SteamDB** links. |
| 🕹️ | **Steam Account & Play Data** | Dedicated **Accounts** tab next to Settings showing all owned Steam games with exact hashed `library_capsule` vertical posters, live **sync progress toast**, Steam ownership badges, **playtime**, **last played**, and **achievements** on game details. |
| 🎁 | **Epic Free Games This Week** | Distinct promotional gradient section pulling live **FREE NOW** & **COMING SOON** giveaways from Epic Games Store (zero login needed) with one-tap claim links. |
| ✨ | **Recommended For You** | Zero-secret **on-device recommender** placed above **Trending Now** with a distinct gradient — ranks modern, already-released IGDB games (8-year window, excludes owned/saved titles & unreleased/TBA games) from your **Steam playtime**, **Favorites**, and **custom lists**, with explainable *"Because you played…"* / *"Similar to…"* reasons and an always-visible onboarding state. |
| 🗂️ | **Offline Library & Custom Lists** | One-tap **Favorites** plus unlimited **user-created categories** (custom name, color & icon) stored offline in **Room**. |
| 📚 | **Paginated Home "See all"** | **See all →** button on *Trending Now*, *Top Rated*, *Upcoming Releases*, and *Recently Released* opening full adaptive grids with **Load more games**. |
| 🎨 | **Frosted Glass, Light & Dark** | Floating **glass capsule bottom nav bar** (5 tabs), frosted glass cards, crisp **Light Mode**, and true **`#000000` Dark Mode** with stepped high-contrast surfaces. |
| 📱 | **Adaptive & High Refresh Rate** | `WindowSizeClass` support with **animated tablet split-pane** (full dashboard → 50/50 split on selection), **hoisted scroll positions** across all tabs/details, and requests the device's **highest display refresh rate** (90/120/144Hz). |
| 🛡️ | **Hardened Release Errors** | Technical API diagnostics stay visible in **Debug** builds for troubleshooting, while **Release** builds show clean, non-revealing messages. |

---

## 🏗️ Architecture

GameVault separates **UI**, **domain**, **data**, **networking**, and **persistence** across **11 Android modules**.

```mermaid
flowchart LR
    subgraph Android["GameVault — Standalone Android App (11 Modules)"]
        UI["feature:*\nHome • Explore • Detail • Library/Accounts • Settings"]
        DATA["core:data\n(Repositories + Daily Min History)"]
        KEYSTORE["SecureCredentialStore\n(Android Keystore AES-256-GCM)"]
        ROOM["core:database\n(Room v2: Library, Cache, price_history)"]
        NET["core:network\n(IGDB • Steam Store/Web • Epic • CheapShark • FX)"]
        COIL["Coil Image Cache\n(25% RAM + 128 MB Disk LRU)"]

        UI --> DATA
        UI --> COIL
        DATA --> ROOM
        DATA --> NET
        NET --> KEYSTORE
    end

    subgraph External["Direct HTTPS APIs"]
        IGDB["Twitch OAuth2 & IGDB v4"]
        STEAM["Steam Store, Web API &\nIStoreBrowseService"]
        EPIC["Epic Games Store\n(freeGamesPromotions)"]
        CS["CheapShark Deals & FX Rates\n(open.er-api.com)"]
    end

    NET --> IGDB
    NET --> STEAM
    NET --> EPIC
    NET --> CS
```

### Module Map

```text
GameVault/
└── android/                         # Kotlin 2.3 + Compose Material 3 (AGP 9.0.1, Gradle 9.1)
    ├── app/                         # AppContainer DI, MainActivity, MainViewModel, unit tests
    ├── core/
    │   ├── model/                   # Domain models (Game, Pricing, Steam, Epic, RecommendedGame), enums & match key helper
    │   ├── network/                 # DirectIgdb, SteamPrice, SteamLibrary, EpicFreeGames, CheapShark, FX clients
    │   ├── database/                # Room v2 DB (favorites, categories, cache, price_history + MIGRATION_1_2)
    │   ├── data/                    # SecureCredentialStore, RecommendationEngine, Settings & Game/Library/PriceHistory repos
    │   └── ui/                      # Light & Dark themes, GlassCard, GameCard, SteamOwnedGameCard, SteamLogoIcon
    └── feature/
        ├── home/                    # Epic Free Games promo, Recommended For You, Spotlight, Carousels & HomeSectionScreen ("See all")
        ├── search/                  # Debounced Explore search, filter sheet & adaptive grid
        ├── detail/                  # Hero page, SteamPlayDataCard, PriceChartCard, gallery, trailers, similar games
        ├── library/                 # LibraryScreen (Favorites & custom lists) + AccountsScreen (Steam owned games)
        └── settings/                # Steam Account card, Currency, Theme, Twitch/Steam setup & IsolatedWebBrowserDialog
```

---

## 🔐 Setup Flows

### Isolated In-App Developer Browser
- Opens the **Twitch Developer Console** and **Steam API Key** page inside an ephemeral, isolated in-app WebView so Android App Links don't hijack them into the native Twitch/Steam apps.
- **Session isolation:** Clears cookies, WebStorage, cache, form data, and history **before loading and on close**; blocks custom schemes (`twitch://`, `steam://`, `intent://`); disables file/content access and mixed content.
- **No credential scraping:** Zero `JavascriptInterface` bridges and zero page/credential readback. Only write-only CSS/layout polish runs on `dev.twitch.tv/console/` in Mobile mode (auto-collapses the wide sidebar, stacks narrow cards, hides marketing footers); login/2FA hosts are never touched.
- **Device-aware Mobile / Desktop mode:** Phones default to **Mobile** and tablets (`sw >= 600dp`) default to **Desktop**, with a one-tap toggle in the top bar.
- **Clipboard capture chips:** Copy a key and tap a bottom chip to validate format, fill the masked field, **clear the clipboard immediately**, and **auto-close** the browser once all required values are set. Quick **Paste** icons are also built into every setup field (with **no** reveal toggle on secret keys).

### Twitch / IGDB Keys (Required on First Launch)
1. Requires a free **Twitch account with 2FA** enabled.
2. Read the **`IMPORTANT`** instructions (bolded key values, **7-second timer** before opening the in-app console), create an app with a **GLOBALLY UNIQUE Name** (e.g., `GameVault-YourName-2026`), OAuth Redirect URL: `https://localhost`, Category: `Application Integration`.
3. Capture the **Client-ID** (`Use → Client ID`) and **Client-Secret** (`Use → Secret`, shown only once!) into permanently masked boxes — clipboard clears automatically and the browser closes once both are set.
4. **10-second reading timer** on Submit, with warnings on how device-bound keys can be erased.

### Steam Account & Library Sync (Optional — Top of Settings)
1. Requires a **non-limited Steam account** (at least **$5 USD or equivalent** spent/added to Steam Wallet — required by Valve to register an API key) with **My profile** & **Game details** set to **Public**.
2. Read the **`IMPORTANT`** instructions (**7-second timer** before opening the in-app page), register a free 32-character key at [steamcommunity.com/dev/apikey](https://steamcommunity.com/dev/apikey), copy it, and tap **`Use → API Key`**.
3. Tap **`My Profile URL`** in the browser's top bar (stays signed in), then tap **`Use This Profile URL`** — or copy your 17-digit `SteamID64` / profile link and tap **`Use → ID / URL`**. The browser **auto-closes** once both are captured.
4. **10-second reading timer** on connect; automatic startup sync with a live **bottom progress bar toast** (`synced / total games`).
5. **Log Out** opens a confirmation dialog with a **5-second countdown** explicitly warning that the saved Steam API key will also be removed from the device.
6. Non-Steam users see a clickable **10-second bottom promo toast** on launch leading straight to **Settings → Login to Steam**.

*(Both setup/update screens handle system Back navigation cleanly without exiting the app.)*

---

## 💰 Pricing & History Graph

| Layer | Source | Behavior |
| :--- | :--- | :--- |
| **Card Badges** | Valve Steam `storesearch` | Single lightweight call per card, true regional price or **`Free to Play`**, zero CheapShark quota drained. |
| **Detail Primary** | Valve Steam `appdetails` | Exact regional final **and retail** prices (`Steam Price`, `Steam Retail`), plus `is_free` check when `price_overview` is empty (`"data": []`). |
| **Detail Enrichment** | CheapShark *(optional)* | Single Mutex-paced request per open paid game for **All-Time Low** + multi-store comparison. If Steam's regional price is lower than CheapShark's converted US price, KPIs & chart highlight **Steam** as the true lowest and label CheapShark's dot **`US Store Low*`**. |
| **History Chart** | Room `price_history` + CheapShark | One **minimum price per calendar day**, only recorded when changed since the previous recorded day. Top-of-card USD conversion notice, Y-axis labels, dashed Retail line, tap-to-inspect points, and **SteamDB** link chip. |

---

## 🎨 Themes & Adaptive UI

| Screen Class | Navigation | Layout |
| :--- | :--- | :--- |
| **Compact** *(Phones)* | Floating Glass Capsule Bar *(5 tabs: Home, Explore, Library, Accounts, Settings)* | Adaptive 2-column grids, full-screen Detail view |
| **Medium** *(Foldables / Small Tablets)* | Navigation Rail | 3–4-column adaptive grids |
| **Expanded** *(Tablets / Landscape)* | Navigation Rail | Full-width dashboard that **animates to 50/50 split-pane** when a game is selected |

| Palette | Canvas | Cards | Sheets / Dialogs | Hairline Borders | Accent |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Light** *(Default)* | `#F7F8FC` | Frosted White | `#EBEDF6` | `#E3E7F1` | `#4F46E5` |
| **Dark** | `#000000` | Stepped Frosted Glass | `#1E1E29` | `#323244` | `#818CF8` |

> Scroll positions across **Home**, **See all**, **Explore**, **Library**, **Accounts**, and **Settings** are preserved when opening games or switching tabs.

---

## ⚡ Caching & Performance

| Layer | Cached Resource | TTL / Policy |
| :--- | :--- | :--- |
| **In-Memory (`DirectIgdbClient`)** | Genres & Platforms | **24 hours** |
| **In-Memory (`DirectIgdbClient`)** | Twitch OAuth2 Bearer Token | **`expires_in - 5 min`** |
| **In-Memory (`DirectIgdbClient`)** | Game Details | **60 minutes** |
| **In-Memory (`DirectIgdbClient`)** | Discover Feed / "See all" / Recommendations | **30 min / 15 min / 30 min** |
| **In-Memory (`DirectIgdbClient`)** | Search Queries | **10 minutes** |
| **In-Memory (`SteamPriceClient`)** | Free-to-Play / Paid / Missing | **6 hr / 30 min / 5 min** |
| **In-Memory (`EpicFreeGamesClient`)** | Epic Free Promotions Feed | **30 minutes** |
| **In-Memory (`CheapSharkClient`)** | Deals & Store Names + 429 Cooldown | **30 min / 24 hr / 45–120s** |
| **In-Memory (`ExchangeRateClient`)** | USD FX Rates (`open.er-api.com`) | **12 hours** |
| **Room DB v2** | Favorites, Custom Categories, Cache & Daily-Min Price History | **Persistent (Offline)** |
| **Coil** | Cover Art, Hashed Steam `library_capsule` Posters & Screenshots | **25% RAM + 128 MB Disk LRU** |

---

## 🚀 Quick Start

### Prerequisites
- **Android Studio** with Android SDK `36` (`minSdk 26`)
- **JDK 25** (or 21+) — Gradle `9.1.0` wrapper included
- A free **Twitch account with 2FA** (for IGDB v4 keys)
- *(Optional)* A **non-limited Steam account** with a free Steam Web API Key (for library sync & play data)

### Build & Test via CLI
```powershell
cd android
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon

# Build signed release APK (requires keystore.properties)
.\gradlew.bat :app:assembleRelease --no-daemon

# Install release APK in-place (preserves local encrypted keys & library)
adb install -r "app\build\outputs\apk\release\GameVault-v1.1.1-release.apk"
```

---

## 🛡️ Security & Repo Notes
- Zero cleartext HTTP — all API calls go directly over **HTTPS**.
- Encrypted credentials (`gamevault_secure_prefs.xml`) are excluded from Android cloud backup & device transfer.
- Isolated WebView wipes cookies, WebStorage, cache, form data & history on open and close; clipboard capture clears copied credentials immediately after capture or submit.
- `.env`, `local.properties`, `keystore.properties`, `*.jks`/`*.keystore`, and `*.apk` are excluded via [`.gitignore`](.gitignore).
- Technical error details are shown only in `BuildConfig.DEBUG` builds; Release APKs display clean generic messages.
- This repository uses **Git SHA-256** object hashing (requires Git 2.42+).

---

<div align="center">

Built with **Kotlin**, **Jetpack Compose**, **Room**, **IGDB v4**, **Steam API**, and **Epic Games Store**  
<sub>Made for gamers who like their libraries clean, fast, and dark.</sub>

</div>
