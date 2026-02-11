package com.barath.gceshostel.di

import android.content.Context
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.data.api.AdminApi
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.AuthInterceptor
import com.barath.gceshostel.data.cloud.RateLimitHeaderInterceptor
import com.barath.gceshostel.data.cloud.RateLimitManager
import com.barath.gceshostel.data.cloud.interceptors.CircuitBreakerInterceptor
import com.barath.gceshostel.data.cloud.interceptors.NetworkAnalyticsInterceptor
import com.barath.gceshostel.data.cloud.interceptors.RetryInterceptor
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
        rateLimitInterceptor: RateLimitHeaderInterceptor,
        retryInterceptor: RetryInterceptor,
        circuitBreakerInterceptor: CircuitBreakerInterceptor,
        networkAnalyticsInterceptor: NetworkAnalyticsInterceptor,
        @BaseUrl baseUrl: String
    ): Retrofit {

        val contentType = "application/json".toMediaType()
        val json = Json {
            ignoreUnknownKeys = true
            classDiscriminator = "type"
        }

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
        }

        val connectionPool = ConnectionPool(5, 5, TimeUnit.MINUTES)

        val client = okhttp3.OkHttpClient.Builder()
            .connectionPool(connectionPool)
            .addInterceptor(circuitBreakerInterceptor) // 1. Fail fast if circuit open
            .addInterceptor(retryInterceptor)          // 2. Retry if failed (and circuit closed)
            .addInterceptor(authInterceptor)           // 3. Add Token
            .addInterceptor(rateLimitInterceptor)      // 4. Rate Limiting
            .addInterceptor(networkAnalyticsInterceptor) // 5. Measure latency
            .addInterceptor(loggingInterceptor)        // 6. Log details
            .connectTimeout(15, TimeUnit.SECONDS)      // Tuned to 15s
            .readTimeout(15, TimeUnit.SECONDS)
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
    fun provideAdminApi(retrofit: Retrofit): AdminApi {
        return retrofit.create(AdminApi::class.java)
    }

    @Singleton
    @Provides
    fun provideLocalBroadcastManager(
        @ApplicationContext context: Context
    ): LocalBroadcastManager {
        return LocalBroadcastManager.getInstance(context)
    }
}