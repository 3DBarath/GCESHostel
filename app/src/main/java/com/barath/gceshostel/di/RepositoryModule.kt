package com.barath.gceshostel.di

import com.barath.gceshostel.data.repository.AdminRepositoryImpl
import com.barath.gceshostel.data.repository.AuthRepositoryImpl
import com.barath.gceshostel.data.repository.DeveloperRepositoryImpl
import com.barath.gceshostel.data.repository.MenuRepositoryImpl
import com.barath.gceshostel.data.repository.ReviewAnalyticsRepositoryImpl
import com.barath.gceshostel.data.repository.ReviewRepositoryImpl
import com.barath.gceshostel.data.repository.SmartFoodRepositoryImpl
import com.barath.gceshostel.domain.repository.AdminRepository
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.domain.repository.DeveloperRepository
import com.barath.gceshostel.domain.repository.MenuRepository
import com.barath.gceshostel.domain.repository.ReviewAnalyticsRepository
import com.barath.gceshostel.domain.repository.ReviewRepository
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository
    @Binds abstract fun bindMenuRepository(impl: MenuRepositoryImpl): MenuRepository
    @Binds abstract fun bindSmartFoodRepository(impl: SmartFoodRepositoryImpl): SmartFoodRepository
    @Binds abstract fun bindReviewRepository(impl: ReviewRepositoryImpl): ReviewRepository
    @Binds abstract fun bindReviewAnalyticsRepository(impl: ReviewAnalyticsRepositoryImpl): ReviewAnalyticsRepository
    @Binds abstract fun bindAdminRepository(impl: AdminRepositoryImpl): AdminRepository
    @Binds abstract fun bindDeveloperRepository(impl: DeveloperRepositoryImpl): DeveloperRepository
}
