package com.gamevault

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.gamevault.core.data.GameRepository
import com.gamevault.core.data.LibraryRepository
import com.gamevault.core.data.SettingsRepository
import com.gamevault.core.database.GameVaultDatabase
import com.gamevault.core.model.AppSettings
import com.gamevault.core.network.DirectIgdbClient
import com.gamevault.core.network.DynamicBaseUrlInterceptor
import com.gamevault.core.network.NetworkFactory

class AppContainer(application: Application) {
    val baseUrlInterceptor = DynamicBaseUrlInterceptor(AppSettings.DEFAULT_BACKEND_URL)
    val api = NetworkFactory.createApi(baseUrlInterceptor)
    val directClient = DirectIgdbClient(
        clientId = BuildConfig.TWITCH_CLIENT_ID,
        clientSecret = BuildConfig.TWITCH_CLIENT_SECRET
    )
    val database = GameVaultDatabase.build(application)
    val settingsRepository = SettingsRepository(application, baseUrlInterceptor)
    val gameRepository = GameRepository(
        api = api,
        directClient = directClient,
        connectionModeProvider = settingsRepository::activeConnectionMode,
        cacheDao = database.cacheDao(),
        libraryDao = database.libraryDao()
    )
    val libraryRepository = LibraryRepository(database.libraryDao())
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
