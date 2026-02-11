package com.barath.gceshostel.di

import android.content.Context
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.data.api.AdminApi
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.AuthInterceptor
import com.barath.gceshostel.data.cloud.RateLimitHeaderInterceptor
import com.barath.gceshostel.data.cloud.RateLimitManager
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import jakarta.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit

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
        @BaseUrl baseUrl: String
    ): Retrofit {

        val contentType = "application/json".toMediaType()
        val json = Json {
            ignoreUnknownKeys = true
            classDiscriminator = "type"
        }

        val client = okhttp3.OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(rateLimitInterceptor) // Add rate limit header interceptor
            .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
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