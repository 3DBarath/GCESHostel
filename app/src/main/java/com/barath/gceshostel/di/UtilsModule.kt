package com.barath.gceshostel.di

import android.content.Context
import com.barath.gceshostel.data.local.AndroidDeviceInfoProvider
import com.barath.gceshostel.domain.DeviceInfoProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Binds data-layer implementations to domain-layer interfaces.
 * Keeps [DeviceInfoProvider] decoupled from its Android implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
object UtilsModule {

    @Singleton
    @Provides
    fun provideDeviceInfoProvider(
        @ApplicationContext context: Context
    ): DeviceInfoProvider = AndroidDeviceInfoProvider(context)
}
