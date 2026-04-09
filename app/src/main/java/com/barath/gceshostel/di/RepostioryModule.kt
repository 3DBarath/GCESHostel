package com.barath.gceshostel.di

import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.repository.AuthRepositoryImpl
import com.barath.gceshostel.data.repository.MenuRepositoryImpl
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.domain.repository.MenuRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
object RepostioryModule {

    @Singleton
    @Provides
    fun provideAuthRepository(
        apiService: ApiService,
        sessionManager: com.barath.gceshostel.data.local.SessionManager
    ): AuthRepository {
        return AuthRepositoryImpl(apiService, sessionManager)
    }

    @Singleton
    @Provides
    fun provideMenuRepository(
        apiService: ApiService,
        sessionManager: com.barath.gceshostel.data.local.SessionManager
    ): MenuRepository {
        return MenuRepositoryImpl(apiService, sessionManager)
    }

    @Singleton
    @Provides
    fun provideSmartFoodRepository(
        apiService: ApiService,
        sessionManager: com.barath.gceshostel.data.local.SessionManager
    ): com.barath.gceshostel.domain.repository.SmartFoodRepository {
        return com.barath.gceshostel.data.repository.SmartFoodRepositoryImpl(apiService, sessionManager)
    }

    @Singleton
    @Provides
    fun provideReviewRepository(
        apiService: ApiService,
        sessionManager: com.barath.gceshostel.data.local.SessionManager
    ): com.barath.gceshostel.domain.repository.ReviewRepository {
        return com.barath.gceshostel.data.repository.ReviewRepositoryImpl(apiService, sessionManager)
    }

    @Singleton
    @Provides
    fun provideReviewAnalyticsRepository(
        apiService: ApiService
    ): com.barath.gceshostel.domain.repository.ReviewAnalyticsRepository {
        return com.barath.gceshostel.data.repository.ReviewAnalyticsRepositoryImpl(apiService)
    }

    @Singleton
    @Provides
    fun provideAdminRepository(
        apiService: ApiService,
        sessionManager: com.barath.gceshostel.data.local.SessionManager,
        authRepository: dagger.Lazy<AuthRepository>
    ): com.barath.gceshostel.domain.repository.AdminRepository {
        return com.barath.gceshostel.data.repository.AdminRepositoryImpl(apiService, sessionManager, authRepository)
    }

    @Singleton
    @Provides
    fun provideDeveloperRepository(
        apiService: ApiService
    ): com.barath.gceshostel.domain.repository.DeveloperRepository {
        return com.barath.gceshostel.data.repository.DeveloperRepositoryImpl(apiService)
    }
}