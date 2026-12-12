package com.barath.gceshostel.di

import android.content.Context
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.AuthInterceptor
import com.barath.gceshostel.data.cloud.RateLimitHeaderInterceptor
import com.barath.gceshostel.data.cloud.RateLimitManager
import com.barath.gceshostel.data.cloud.interceptors.CircuitBreakerInterceptor
import com.barath.gceshostel.data.cloud.interceptors.DynamicBaseUrlInterceptor
import com.barath.gceshostel.data.cloud.interceptors.NetworkAnalyticsInterceptor
import com.barath.gceshostel.data.cloud.TokenAuthenticator
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import jakarta.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Named

@InstallIn(SingletonComponent::class)
@Module
object NetworkModule {

    @BaseUrl
    @Provides
    @Singleton
    fun provideBaseUrl(): String = BuildConfig.API_BASE_URL

    @Singleton
    @Provides
    fun provideRateLimitManager(): RateLimitManager {
        return RateLimitManager()
    }

    @Singleton
    @Provides
    fun provideRetrofit(
        authInterceptor: AuthInterceptor,
        tokenAuthenticator: TokenAuthenticator,
        rateLimitInterceptor: RateLimitHeaderInterceptor,
        circuitBreakerInterceptor: CircuitBreakerInterceptor,
        dynamicBaseUrlInterceptor: DynamicBaseUrlInterceptor,
        networkAnalyticsInterceptor: NetworkAnalyticsInterceptor,
        roomGateInterceptor: com.barath.gceshostel.data.cloud.RoomGateInterceptor,
        @BaseUrl baseUrl: String,
        @ApplicationContext context: Context
    ): Retrofit {

        val contentType = "application/json".toMediaType()
        val json = Json {
            ignoreUnknownKeys = true
            classDiscriminator = "type"
            coerceInputValues = true
        }

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
        }

        val connectionPool = ConnectionPool(5, 5, TimeUnit.MINUTES)

        val cacheSize = 10L * 1024 * 1024 // 10 MB
        val cache: okhttp3.Cache? = try {
            okhttp3.Cache(java.io.File(context.cacheDir, "http_cache"), cacheSize)
        } catch (e: Exception) {
            Log.e("NetworkModule", "Failed to create HTTP cache, proceeding without it", e)
            null
        }

        val client = okhttp3.OkHttpClient.Builder()
            .apply { if (cache != null) cache(cache) }
            .connectionPool(connectionPool)
            .authenticator(tokenAuthenticator)
            .addInterceptor(dynamicBaseUrlInterceptor)
            .addInterceptor(circuitBreakerInterceptor)
            .addInterceptor(authInterceptor)
            .addInterceptor(roomGateInterceptor)
            .addInterceptor(rateLimitInterceptor)
            .addInterceptor(networkAnalyticsInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Singleton
    @Provides
    fun provideApiService(retrofit: Retrofit): ApiService {
        return retrofit.create(ApiService::class.java)
    }

    @Singleton
    @Provides
    @Named("Bare")
    fun provideBareOkHttpClient(): okhttp3.OkHttpClient {
        return okhttp3.OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    @Singleton
    @Provides
    fun provideLocalBroadcastManager(
        @ApplicationContext context: Context
    ): LocalBroadcastManager {
        return LocalBroadcastManager.getInstance(context)
    }
}