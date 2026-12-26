package com.gamevault.core.network

import com.gamevault.core.model.AppSettings
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Allows changing the Spring Boot backend URL from Settings at runtime with zero app restart.
 */
class DynamicBaseUrlInterceptor(initialUrl: String) : Interceptor {
    private val targetRef = AtomicReference(normalizeBaseUrl(initialUrl))

    fun setBaseUrl(rawUrl: String) {
        targetRef.set(normalizeBaseUrl(rawUrl))
    }

    fun getBaseUrl(): String = targetRef.get()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val target = targetRef.get().toHttpUrlOrNull() ?: return chain.proceed(original)
        val newUrl = original.url.newBuilder()
            .scheme(target.scheme)
            .host(target.host)
            .port(target.port)
            .build()
        return chain.proceed(original.newBuilder().url(newUrl).build())
    }

    companion object {
        fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim().ifEmpty { AppSettings.DEFAULT_BACKEND_URL }
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "http://$trimmed"
            }
            return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        }
    }
}

object NetworkFactory {
    fun createApi(baseUrlInterceptor: DynamicBaseUrlInterceptor): GameVaultApi {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(baseUrlInterceptor)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(AppSettings.DEFAULT_BACKEND_URL)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GameVaultApi::class.java)
    }
}
