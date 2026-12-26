<div align="center">

<img src="https://img.shields.io/badge/%F0%9F%8E%AE-GameVault-4F46E5?style=for-the-badge&labelColor=0F172A" alt="GameVault" />

# **GameVault**

### *Discover, explore, and organize every world you play.*

A sleek, **100% standalone**, multi-module **Android** video game database app built with **Kotlin & Jetpack Compose (Material 3)** — powered directly by the **IGDB v4 API** with hardware-backed local encryption.

<p>
  <img src="https://img.shields.io/badge/Kotlin-2.3.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.3" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/AGP-9.0.1-3DDC84?style=flat-square&logo=android&logoColor=white" alt="AGP 9.0.1" />
  <img src="https://img.shields.io/badge/Gradle-9.1.0-02303A?style=flat-square&logo=gradle&logoColor=white" alt="Gradle 9.1" />
  <img src="https://img.shields.io/badge/Room-2.8.0-0F766E?style=flat-square" alt="Room 2.8" />
  <img src="https://img.shields.io/badge/IGDB-v4_API-9146FF?style=flat-square&logo=twitch&logoColor=white" alt="IGDB v4" />
  <img src="https://img.shields.io/badge/Security-AES--256--GCM-16A34A?style=flat-square&logo=android&logoColor=white" alt="Android Keystore AES-256-GCM" />
  <img src="https://img.shields.io/badge/Git-SHA--256-F05032?style=flat-square&logo=git&logoColor=white" alt="Git SHA-256" />
</p>

<p>
  <a href="#-highlights">Highlights</a> •
  <a href="#-architecture">Architecture</a> •
  <a href="#-first-launch-setup">Setup Flow</a> •
  <a href="#-themes--adaptive-ui">Themes &amp; UI</a> •
  <a href="#-caching--performance">Caching</a> •
  <a href="#-quick-start">Quick Start</a>
</p>

</div>

---

## ✨ Highlights

| | Feature | Details |
| :-: | :--- | :--- |
| 🚀 | **Zero External Server** | Completely standalone mobile app — talks directly to **Twitch OAuth2** & **IGDB v4** on demand over **HTTPS** with no backend to host or keep alive. |
| 🔐 | **Encrypted On-Device Keys** | First-launch onboarding seals your Twitch **Client-ID** & **Client-Secret** using hardware-backed **Android Keystore (AES-256-GCM)**, excluded from cloud backups and device transfers. |
| 🎨 | **Light + True AMOLED Dark** | Launches crisp in **Light Mode**, with an optional **true `#000000` AMOLED Dark Mode** using stepped charcoal surfaces & hairline dividers for sharp contrast. |
| 📱 | **Phones, Foldables & Tablets** | Edge-to-edge **Material 3** with `WindowSizeClass`: Bottom Bar on phones, Navigation Rail on foldables, and **Two-Pane List–Detail** on expanded tablets. |
| 🗂️ | **Offline Library & Custom Lists** | One-tap **Favorites** plus unlimited **user-created categories** (custom name, color & icon, many-to-many assignments) stored offline in **Room**. |
| 🎬 | **Rich Game Details** | Collapsing hero art, critic & user scores, genres/platforms/modes, **fullscreen swipeable screenshot gallery**, YouTube trailer links & similar games. |
| 🔍 | **Smart Search & Filters** | Debounced search, removable recent searches, Genre / Platform / Year / Sort filter bottom sheet, adaptive grids & pagination. |

---

## 🏗️ Architecture

GameVault cleanly separates **UI**, **domain**, **data**, **networking**, and **persistence** across **11 Android modules**.

```mermaid
flowchart LR
    subgraph Android["GameVault — Standalone Android App (11 Modules)"]
        UI["feature:*\nHome • Explore • Detail • Library • Settings"]
        DATA["core:data\n(Repositories + SWR Cache)"]
        KEYSTORE["SecureCredentialStore\n(Android Keystore AES-256-GCM)"]
        ROOM["core:database\n(Room: Favorites, Categories, Cache)"]
        NET["core:network\n(DirectIgdbClient • OkHttp • ≤4 req/s)"]
        COIL["Coil Image Cache\n(25% RAM + 128 MB Disk LRU)"]

        UI --> DATA
        UI --> COIL
        DATA --> ROOM
        DATA --> NET
        NET --> KEYSTORE
    end

    subgraph External["Direct HTTPS APIs"]
        TWITCH["Twitch OAuth2\nid.twitch.tv/oauth2/token"]
        IGDB["IGDB v4 API\napi.igdb.com/v4/*"]
    end

    NET -- "client_credentials" --> TWITCH
    NET -- "Apicalypse POST" --> IGDB
```

### Module Map

```text
GameVault/
└── android/                     # Kotlin 2.3 + Compose Material 3 (AGP 9.0.1, Gradle 9.1)
    ├── app/                     # AppContainer DI, adaptive icon & monochrome, MainActivity
    ├── core/
    │   ├── model/               # Pure Kotlin domain models, enums & UiResult
    │   ├── network/             # DirectIgdbClient (OAuth2, rate limit, Apicalypse, TTL cache)
    │   ├── database/            # Room DB (favorites, custom categories, cross-refs, cache)
    │   ├── data/                # SecureCredentialStore, SettingsRepository, Game/Library repos
    │   └── ui/                  # Light & AMOLED Dark themes, cards, shimmers, bottom sheets
    └── feature/
        ├── home/                # Spotlight hero & Discover carousels
        ├── search/              # Debounced search, recent chips & filter sheet
        ├── detail/              # Hero page, fullscreen pager gallery, trailers, similar games
        ├── library/             # Favorites + custom category CRUD, search & sort
        └── settings/            # Theme, Dynamic Color, Twitch key setup & management
```

---

## 🔐 First-Launch Setup

When **GameVault** opens and either **Client-ID** or **Client-Secret** is missing on the device, a guided one-time setup screen appears (~3–5 minutes):

1. Step-by-step instructions to create a free **Twitch Developer App** (requires 2FA, OAuth Redirect URL: `https://localhost`, category: `Application Integration`).
2. Direct link to the [Twitch Developer Console](https://dev.twitch.tv/console/apps).
3. Permanently masked **Client-ID** & **Client-Secret** inputs (no reveal toggle).
4. **10-second reading timer** on the Submit button with progress indicator.
5. Clear warning notes on how locally encrypted keys could be erased (uninstall, Clear Data, factory reset, new device transfer, or *Clear Keys* in Settings).

Keys can be updated or wiped anytime from **Settings → Twitch & IGDB Keys**.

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

> Optional **Material You Dynamic Color** on Android 12+ preserves the true `#000000` AMOLED background even with wallpaper-matched dark accents.

---

## ⚡ Caching & Performance

| Layer | Cached Resource | TTL / Policy |
| :--- | :--- | :--- |
| **In-Memory (`DirectIgdbClient`)** | Genres & Platforms | **24 hours** |
| **In-Memory (`DirectIgdbClient`)** | Twitch OAuth2 Bearer Token | **`expires_in - 5 min`** |
| **In-Memory (`DirectIgdbClient`)** | Game Details | **60 minutes** |
| **In-Memory (`DirectIgdbClient`)** | Discover Feed | **30 minutes** |
| **In-Memory (`DirectIgdbClient`)** | Normalized Search Queries | **10 minutes** |
| **Room DB** | Favorites, Custom Categories & Saved Metadata | **Persistent (Offline)** |
| **Room DB** | Last Discover Snapshot & Recent Searches | **Stale-While-Revalidate** |
| **Coil** | Cover Art & Screenshots | **25% RAM + 128 MB Disk LRU** |

---

## 🚀 Quick Start

### Prerequisites
- **Android Studio** with Android SDK `36` (`minSdk 26`)
- **JDK 25** (or 21+) — Gradle `9.1.0` wrapper included
- A free **Twitch account with 2FA** to generate your own IGDB API keys (entered on first launch)

### Run in Android Studio
1. Open `android/` in **Android Studio**.
2. Wait for Gradle Sync, select your phone/tablet/emulator, and click **Run (▶)**.
3. Complete the one-time **Connect GameVault** screen with your Twitch **Client-ID** & **Client-Secret**.

### Build & Test via CLI
```powershell
cd android
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest

# Install debug APK to a connected phone/tablet/emulator
adb install -r "app\build\outputs\apk\debug\app-debug.apk"
```

---

## 🛡️ Security & Repo Notes
- Zero cleartext HTTP — all API calls go directly over **HTTPS** (`id.twitch.tv`, `api.igdb.com`).
- Encrypted credentials (`gamevault_secure_prefs.xml`) are excluded from Android cloud backup & device transfer.
- `.env`, `local.properties`, `*.jks`/`*.keystore`, and `*.apk` are excluded via [`.gitignore`](.gitignore).
- This repository uses **Git SHA-256** object hashing (requires Git 2.42+).

---

<div align="center">

Built with **Kotlin**, **Jetpack Compose**, **Room**, and **IGDB v4**  
<sub>Made for gamers who like their libraries clean, fast, and AMOLED-black.</sub>

</div>
