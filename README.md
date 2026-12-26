# GameVault

Adaptive multi-module **Android** video game database app (**Kotlin + Jetpack Compose / Material 3**) backed by a **Spring Boot 3.5 (Java 21)** proxy service for the **IGDB v4 API**.

- **Dual Connection Modes (switch anytime in Settings):**
  - **On-Device (Standalone — default):** Zero external server required! Runs directly inside the APK on demand via OkHttp + Coroutines (uses `TWITCH_CLIENT_ID` & `TWITCH_CLIENT_SECRET` from gitignored `android/local.properties` or OS env vars at build time; falls back to Mock Mode if blank).
  - **Spring Proxy:** Uses the Spring Boot 3.5 backend (`http://10.0.2.2:8095/` on emulator or LAN/HTTPS URL) so `Client-Secret` never ships inside a public APK.
- **Runs immediately in Mock Mode:** Includes 24 curated games with locally rendered SVG covers & screenshots (zero internet needed to demo).
- **Light default + True AMOLED Dark Mode:** `#000000` canvas with stepped charcoal surfaces & hairline dividers for crisp contrast.
- **Adaptive layouts:** Bottom bar on phones, Navigation Rail on foldables/small tablets, and **two-pane List-Detail** on expanded tablets/landscape.
- **Offline Library:** Favorites + custom user-created categories (create, rename, delete, accent colors & icons, many-to-many assignments) stored in Room.

## Structure

```text
GameVault/
├── backend/    # Spring Boot 3.5 + Java 21 + Caffeine Cache + IGDB v4 / Mock Mode (Gradle 9.1)
└── android/    # Kotlin + Compose Material 3 multi-module app (AGP 9.0.1, Gradle 9.1)
    ├── app/
    ├── core/   # model, network, database (Room), data, ui
    └── feature/# home, search, detail, library, settings
```

## Quick Start

### 1. Run the Backend (Mock Mode — default)
```powershell
cd "E:\AndroidStudioProjects\GameVault\backend"
.\gradlew.bat bootRun
```
Backend starts at `http://localhost:8095`. Quick check:
- `GET http://localhost:8095/api/v1/health`
- `GET http://localhost:8095/api/v1/games/discover`

### 2. Switch Backend to Live IGDB v4 (Optional)
Set environment variables before starting the backend (never commit secrets):

**Option A — Full Twitch OAuth2 auto-refresh (recommended):**
```powershell
$env:TWITCH_CLIENT_ID = "<YOUR_TWITCH_CLIENT_ID>"
$env:TWITCH_CLIENT_SECRET = "<YOUR_TWITCH_CLIENT_SECRET>"
.\gradlew.bat bootRun
```

**Option B — Pre-issued Bearer token:**
```powershell
$env:TWITCH_CLIENT_ID = "<YOUR_TWITCH_CLIENT_ID>"
$env:IGDB_ACCESS_TOKEN = "<YOUR_IGDB_BEARER_TOKEN>"
.\gradlew.bat bootRun
```
*(Note: IGDB v4 requires **both** `Client-ID` and `Authorization: Bearer <token>` on every request.)*

### 3. Open & Run the Android App
1. Open `E:\AndroidStudioProjects\GameVault\android` in **Android Studio**.
2. Sync Gradle and run on an **Emulator** (default Backend URL is `http://10.0.2.2:8095/`).
3. On a **physical phone** on the same Wi-Fi, open **Settings** inside GameVault and set Backend Base URL to `http://<YOUR_PC_LAN_IP>:8095/`.

Or build from CLI:
```powershell
cd "E:\AndroidStudioProjects\GameVault\android"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

## Caching Layers
- **Backend (Caffeine):** Filters (`24h`), Game Details (`60m`), Discover feed (`30m`), Search queries (`10m`), Twitch OAuth token (`expires_in - 5m`).
- **Android (Room + Coil):** Favorites, custom categories, saved game metadata, last Discover snapshot (stale-while-revalidate), recent searches, and 128 MB disk image cache.
