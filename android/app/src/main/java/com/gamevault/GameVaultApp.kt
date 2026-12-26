package com.gamevault

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.gamevault.core.data.GameRepository
import com.gamevault.core.data.LibraryRepository
import com.gamevault.core.data.PriceHistoryRepository
import com.gamevault.core.data.SecureCredentialStore
import com.gamevault.core.data.SettingsRepository
import com.gamevault.core.database.GameVaultDatabase
import com.gamevault.core.network.CheapSharkClient
import com.gamevault.core.network.DirectIgdbClient
import com.gamevault.core.network.EpicFreeGamesClient
import com.gamevault.core.network.ExchangeRateClient
import com.gamevault.core.network.SteamLibraryClient
import com.gamevault.core.network.SteamPriceClient

class AppContainer(application: Application) {
    val credentialStore = SecureCredentialStore(
        context = application,
        buildConfigClientId = BuildConfig.TWITCH_CLIENT_ID,
        buildConfigClientSecret = BuildConfig.TWITCH_CLIENT_SECRET
    )
    private val initialCreds = credentialStore.loadCredentials()
    val directClient = DirectIgdbClient(
        initialClientId = initialCreds?.clientId.orEmpty(),
        initialClientSecret = initialCreds?.clientSecret.orEmpty()
    )
    val cheapSharkClient = CheapSharkClient()
    val steamPriceClient = SteamPriceClient()
    val steamLibraryClient = SteamLibraryClient()
    val epicFreeGamesClient = EpicFreeGamesClient()
    val exchangeRateClient = ExchangeRateClient()
    val database = GameVaultDatabase.build(application)
    val settingsRepository = SettingsRepository(application)
    val gameRepository = GameRepository(
        directClient = directClient,
        cacheDao = database.cacheDao(),
        libraryDao = database.libraryDao()
    )
    val libraryRepository = LibraryRepository(database.libraryDao())
    val priceHistoryRepository = PriceHistoryRepository(database.priceHistoryDao())
}

class GameVaultApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            // Decode Mock Mode SVG artwork cleanly alongside live IGDB JPEGs
            add(SvgDecoder.Factory())
        }
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.25)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(128L * 1024L * 1024L)
                .build()
        }
        .crossfade(true)
        .build()
}
