package com.example.moneymanager.di

import android.util.Log
import com.example.moneymanager.BuildConfig
import com.example.moneymanager.data.remote.OllamaService
import com.example.moneymanager.domain.repository.SettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/**
 * Rewrites outgoing Retrofit requests so runtime Ollama URL updates in Developer Mode
 * take effect immediately without recreating the Hilt [Retrofit] singleton.
 */
class OllamaBaseUrlInterceptor(
    private val baseUrlProvider: () -> String
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val originalRequest = chain.request()
        val rewrittenUrl = rewriteRequestUrl(originalRequest.url, baseUrlProvider())
        val updatedRequest = originalRequest.newBuilder()
            .url(rewrittenUrl)
            .build()
        return chain.proceed(updatedRequest)
    }

    companion object {
        fun rewriteRequestUrl(originalUrl: HttpUrl, targetBaseUrl: String): HttpUrl {
            val target = targetBaseUrl.trim().toHttpUrlOrNull() ?: return originalUrl
            return originalUrl.newBuilder()
                .scheme(target.scheme)
                .host(target.host)
                .port(target.port)
                .build()
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val FALLBACK_BASE_URL = "http://10.0.2.2:11434/"

    @Provides
    @Singleton
    fun provideOkHttpClient(settingsRepository: SettingsRepository): OkHttpClient {
        val baseUrlInterceptor = OllamaBaseUrlInterceptor { settingsRepository.ollamaBaseUrl.value }

        // 1. Tạo bộ ghi log để xem request/response trong Logcat
        val loggingInterceptor = HttpLoggingInterceptor { message ->
            // Vẫn giữ logic lọc của bạn nếu muốn
            if (message.startsWith("-->") || message.startsWith("<--") || message.contains("FAILED")) {
                Log.d("API_LOG", message)
            }
        }.apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        return OkHttpClient.Builder()
            .addInterceptor(baseUrlInterceptor)
            .addInterceptor(loggingInterceptor)
            // Timeout rộng hơn cho Cloudflare Tunnel + inference trên PC
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        val initialBaseUrl = BuildConfig.OLLAMA_BASE_URL
            .takeIf { it.toHttpUrlOrNull() != null }
            ?: FALLBACK_BASE_URL
        return Retrofit.Builder()
            .baseUrl(initialBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideOllamaService(retrofit: Retrofit): OllamaService {
        return retrofit.create(OllamaService::class.java)
    }
}
