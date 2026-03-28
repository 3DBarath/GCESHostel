package com.barath.gceshostel.domain

/**
 * Domain-layer contract for obtaining a stable, unique device identifier.
 *
 * The domain layer must remain framework-independent. Any Android-specific
 * implementation detail (Context, ANDROID_ID, SharedPreferences) belongs in
 * the data layer, behind this interface.
 */
interface DeviceInfoProvider {
    fun getDeviceId(): String
}
