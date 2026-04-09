package com.barath.gceshostel.data.local

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.common.dto.WeeklyMenuDto
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.*
import kotlinx.serialization.json.*
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionManager @Inject constructor(val dataStore: DataStore<Preferences>) {

    private val IS_LOGGED = booleanPreferencesKey("islogged")
    private val USER_DATA = stringPreferencesKey("user_data")
    private val JWT_TOKEN = stringPreferencesKey("jwt_token")
    private val MANUAL_SERVER_URL = stringPreferencesKey("manual_server_url")
    private val DISABLED_SERVERS = stringSetPreferencesKey("disabled_servers")
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    private val cachedToken = java.util.concurrent.atomic.AtomicReference<String?>(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        // Eagerly warm up the cache synchronously to avoid race conditions on cold start
        try {
            runBlocking {
                val initialToken = dataStore.data
                    .map { it[JWT_TOKEN] }
                    .firstOrNull()
                cachedToken.set(initialToken)
            }
        } catch (e: Exception) {
            Log.e("SessionManager", "Failed to warm up token cache", e)
        }

        // Maintain continuous sync as preferences change
        dataStore.data
            .map { it[JWT_TOKEN] }
            .catch { e ->
                FirebaseCrashlytics.getInstance().recordException(e)
                emit(null)
            }
            .onEach { cachedToken.set(it) }
            .launchIn(scope)
    }

    suspend fun saveToken(token: String) {
        dataStore.edit {
            it[JWT_TOKEN] = token
        }
    }

    suspend fun getToken(): String? {
        val prefs = dataStore.data.firstOrNull() ?: return null
        return prefs[JWT_TOKEN]
    }

    fun getTokenSync(): String? {
        return cachedToken.get()
    }


    private val REFRESH_TOKEN = stringPreferencesKey("refresh_token")

    suspend fun saveRefreshToken(token: String) {
        dataStore.edit {
            it[REFRESH_TOKEN] = token
        }
    }

    suspend fun getRefreshToken(): String? {
        val prefs = dataStore.data.firstOrNull() ?: return null
        return prefs[REFRESH_TOKEN]
    }

    suspend fun clearTokens() {
        dataStore.edit {
            it.remove(JWT_TOKEN)
            it.remove(REFRESH_TOKEN)
        }
    }

    suspend fun clear() {
        dataStore.edit {
            it.clear()
        }
    }

    suspend fun logout() {
        dataStore.edit {
            it[IS_LOGGED] = false
            it.remove(JWT_TOKEN)
            it.remove(REFRESH_TOKEN)
            it.remove(USER_DATA)
        }
    }

    suspend fun getUserId(): String? {

        return getUser().firstOrNull()?.id
    }

    private val ONBOARDING_TOKEN = stringPreferencesKey("onboarding_token")
    suspend fun saveOnboardingToken(token: String) {
        if (com.barath.gceshostel.BuildConfig.DEBUG) Log.d("SESSION_DEBUG", "Saving Token: '[REDACTED]'")
        try {
            dataStore.edit { prefs ->
                prefs[ONBOARDING_TOKEN] = token
            }
            if (com.barath.gceshostel.BuildConfig.DEBUG) Log.d("SESSION_DEBUG", "Token Saved Successfully")
        } catch (e: Exception) {
            FirebaseCrashlytics.getInstance().log("DataStore: Failed to save onboarding token: '$token'")
            FirebaseCrashlytics.getInstance().recordException(e)
            Log.e("SESSION_DEBUG", "Failed to save token", e)
        }
    }

    suspend fun getOnboardingToken(): String? {
        val token = dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    FirebaseCrashlytics.getInstance().log("DataStore: Read error while getting onboarding token (Environmental/Expected)")
                    Log.e("SESSION_DEBUG", "DataStore read error", exception)
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { prefs -> prefs[ONBOARDING_TOKEN] }
            .first()

        if (com.barath.gceshostel.BuildConfig.DEBUG) Log.d("SESSION_DEBUG", "Retrieved Token: '[REDACTED]'")
        return token
    }

    suspend fun saveUser(user: User) {
        val jsonString = json.encodeToString(user)
        dataStore.edit {
            it[USER_DATA] = jsonString
            it[IS_LOGGED] = true
        }
    }

    fun isLogged(): Flow<Boolean> = dataStore.data.map {
        it[IS_LOGGED] ?: false
    }

    suspend fun updateAttendance(isPresent: Boolean) {
        dataStore.edit {
            val jsonString = it[USER_DATA] ?: return@edit
            try {
                val updateUser = when (val user = json.decodeFromString<User>(jsonString)) {
                    is Student -> user.copy(attendance = isPresent)
                    else -> user
                }
                it[USER_DATA] = json.encodeToString<User>(updateUser)

            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to update attendance state to $isPresent")
                FirebaseCrashlytics.getInstance().recordException(e)
                e.printStackTrace()
            }
        }
    }

    suspend fun updateTokenSubscription(tokenId: String, isTaken: Boolean, isAlways: Boolean) {
        Log.d("Session Manager token id:", tokenId)
        dataStore.edit { prefs ->
            val jsonString = prefs[USER_DATA] ?: return@edit
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) {
                    val newActive = user.active_tokens.toMutableList()
                    if (isTaken) {
                        if (!newActive.contains(tokenId)) newActive.add(tokenId)
                    } else {
                        newActive.remove(tokenId)
                    }

                    val newPermanent = user.permanent_tokens.toMutableList()
                    if (isAlways) {
                        if (!newPermanent.contains(tokenId)) newPermanent.add(tokenId)
                    } else {
                        newPermanent.remove(tokenId)
                    }

                    val updatedUser = user.copy(active_tokens = newActive, permanent_tokens = newPermanent)
                    prefs[USER_DATA] = json.encodeToString<User>(updatedUser)

                }
            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to update token subscription for $tokenId (isTaken=$isTaken, isAlways=$isAlways)")
                FirebaseCrashlytics.getInstance().recordException(e)
                e.printStackTrace()
            }
        }
    }

    fun getUser(): Flow<User?> = dataStore.data.map {
        val jsonString = it[USER_DATA]
        if (jsonString.isNullOrEmpty()) null
        else {
            try {
                val user = json.decodeFromString<User>(jsonString)
                user
            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("Persistence: Decoding user data failed. rawStringLength=${jsonString.length}")
                FirebaseCrashlytics.getInstance().recordException(e)
                e.printStackTrace()
                null
            }
        }
    }


    suspend fun updateUserDisableStatus(isEnabled: Boolean, disabledUntil: String?, reason: String?) {
        dataStore.edit { prefs ->
            val jsonString = prefs[USER_DATA] ?: return@edit
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) {
                    val updatedUser = user.copy(
                        isEnabled = isEnabled,
                        disabledUntil = disabledUntil,
                        disableReason = reason
                    )
                    prefs[USER_DATA] = json.encodeToString<User>(updatedUser)
                }
            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to update user disable status (enabled=$isEnabled, until=$disabledUntil)")
                FirebaseCrashlytics.getInstance().recordException(e)
                e.printStackTrace()
            }
        }
    }

    suspend fun updateUserYear(newYear: Int) {
        dataStore.edit { prefs ->
            val jsonString = prefs[USER_DATA] ?: return@edit
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) {
                    val updatedUser = user.copy(year = newYear)
                    prefs[USER_DATA] = json.encodeToString<User>(updatedUser)
                    Log.d("SessionManager", "Updated user year to $newYear")
                }
            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to update user year to $newYear")
                FirebaseCrashlytics.getInstance().recordException(e)
                e.printStackTrace()
            }
        }
    }

    suspend fun updateUserRole(newRole: com.barath.common.data.AdminLevel) {
        dataStore.edit { prefs ->
            val jsonString = prefs[USER_DATA] ?: return@edit
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) {
                    val updatedUser = user.copy(admin_level = newRole)
                    prefs[USER_DATA] = json.encodeToString<User>(updatedUser)
                    Log.d("SessionManager", "Updated user role to $newRole")
                }
            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to update user role to $newRole")
                FirebaseCrashlytics.getInstance().recordException(e)
                e.printStackTrace()
            }
        }
    }


    fun isUserEnabled(): Flow<Boolean> = dataStore.data.map {
        val jsonString = it[USER_DATA]
        if (jsonString != null) {
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) user.isEnabled else true
            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to decode user data for enabled status check")
                FirebaseCrashlytics.getInstance().recordException(e)
                e.printStackTrace()
                true
            }
        } else {
            true
        }
    }


    fun getDisabledUntil(): Flow<String?> = dataStore.data.map {
        val jsonString = it[USER_DATA]
        if (jsonString != null) {
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) user.disabledUntil else null
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        } else {
            null
        }
    }


    fun getDisableReason(): Flow<String?> = dataStore.data.map {
        val jsonString = it[USER_DATA]
        if (jsonString != null) {
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) user.disableReason else null
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        } else {
            null
        }
    }

    private val IS_APP_LOCKED = booleanPreferencesKey("is_app_locked")
    private val APP_LOCK_MESSAGE = stringPreferencesKey("app_lock_message")

    suspend fun updateAppLockStatus(isLocked: Boolean, message: String) {
        dataStore.edit { prefs ->
            prefs[IS_APP_LOCKED] = isLocked
            prefs[APP_LOCK_MESSAGE] = message
            Log.d("SessionManager", "Updated global app lock status: isLocked=$isLocked")
        }
    }

    fun isAppLocked(): Flow<Boolean> = dataStore.data.map {
        it[IS_APP_LOCKED] ?: false
    }

    fun getAppLockMessage(): Flow<String?> = dataStore.data.map {
        it[APP_LOCK_MESSAGE]
    }



    private val WEEKLY_MENU_DATA = stringPreferencesKey("weekly_menu_data")
    private val MENU_NEEDS_UPDATE = booleanPreferencesKey("menu_needs_update")

    suspend fun saveWeeklyMenu(menu: List<WeeklyMenuDto>) {
        try {
            val jsonString = json.encodeToString(menu)
            dataStore.edit {
                it[WEEKLY_MENU_DATA] = jsonString
                it[MENU_NEEDS_UPDATE] = false
            }
        } catch (e: Exception) {
            FirebaseCrashlytics.getInstance().log("Persistence: Failed to save weekly menu data")
            FirebaseCrashlytics.getInstance().recordException(e)
            e.printStackTrace()
        }
    }

    fun getWeeklyMenu(): Flow<List<WeeklyMenuDto>?> = dataStore.data.map {
        val jsonString = it[WEEKLY_MENU_DATA]
        if (jsonString.isNullOrEmpty()) null
        else {
            try {
                json.decodeFromString<List<WeeklyMenuDto>>(jsonString)
            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to decode weekly menu data")
                FirebaseCrashlytics.getInstance().recordException(e)
                e.printStackTrace()
                null
            }
        }
    }

    suspend fun setMenuUpdateNeeded(needed: Boolean) {
        dataStore.edit {
            it[MENU_NEEDS_UPDATE] = needed
        }
    }

    fun isMenuUpdateNeeded(): Flow<Boolean> = dataStore.data.map {
        it[MENU_NEEDS_UPDATE] ?: true
    }


    private val ANALYTICS_DATA = stringPreferencesKey("analytics_data")

    suspend fun saveAnalytics(analytics: List<com.barath.common.dto.FoodAnalyticsDTO>) {
        try {
            val jsonString = json.encodeToString(analytics)
            dataStore.edit {
                it[ANALYTICS_DATA] = jsonString
            }
        } catch (e: Exception) {
            FirebaseCrashlytics.getInstance().log("Persistence: Failed to save food analytics data")
            FirebaseCrashlytics.getInstance().recordException(e)
            e.printStackTrace()
        }
    }

    fun getAnalytics(): Flow<List<com.barath.common.dto.FoodAnalyticsDTO>?> = dataStore.data.map {
        val jsonString = it[ANALYTICS_DATA]
        if (jsonString.isNullOrEmpty()) null
        else {
            try {
                json.decodeFromString<List<com.barath.common.dto.FoodAnalyticsDTO>>(jsonString)
            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to decode food analytics data")
                FirebaseCrashlytics.getInstance().recordException(e)
                e.printStackTrace()
                null
            }
        }
    }

    suspend fun invalidateAnalytics() {
        dataStore.edit {
            it.remove(ANALYTICS_DATA)
        }
    }


    private val WEEKLY_PLAN_DATA = stringPreferencesKey("weekly_plan_data")

    suspend fun saveWeeklyPlan(plan: com.barath.common.dto.WeeklyDietPlanRequest) {
        try {
            val jsonString = json.encodeToString(plan)
            dataStore.edit {
                it[WEEKLY_PLAN_DATA] = jsonString
            }
        } catch (e: Exception) {
            FirebaseCrashlytics.getInstance().log("Persistence: Failed to save weekly diet plan")
            FirebaseCrashlytics.getInstance().recordException(e)
            e.printStackTrace()
        }
    }

    fun getWeeklyPlan(): Flow<com.barath.common.dto.WeeklyDietPlanRequest?> = dataStore.data.map {
        val jsonString = it[WEEKLY_PLAN_DATA]
        if (jsonString.isNullOrEmpty()) null
        else {
            try {
                json.decodeFromString<com.barath.common.dto.WeeklyDietPlanRequest>(jsonString)
            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to decode weekly diet plan")
                FirebaseCrashlytics.getInstance().recordException(e)
                e.printStackTrace()
                null
            }
        }
    }


    suspend inline fun <reified T> saveCache(key: String, data: T, ttlMinutes: Int = 60) {
        try {
            val jsonString = json.encodeToString(data)
            val expiresAt = System.currentTimeMillis() + (ttlMinutes * 60 * 1000)

            dataStore.edit { prefs ->
                prefs[stringPreferencesKey("cache_$key")] = jsonString
                prefs[longPreferencesKey("cache_ttl_$key")] = expiresAt
            }
        } catch (e: Exception) {
            FirebaseCrashlytics.getInstance().log("Persistence: Global Cache write failed for key: $key")
            FirebaseCrashlytics.getInstance().recordException(e)
            e.printStackTrace()
        }
    }

    inline fun <reified T> getCache(key: String): Flow<T?> = dataStore.data.map { prefs ->
        try {
            val jsonString = prefs[stringPreferencesKey("cache_$key")] ?: return@map null
            val expiresAt = prefs[longPreferencesKey("cache_ttl_$key")] ?: return@map null

            if (System.currentTimeMillis() < expiresAt) {
                json.decodeFromString<T>(jsonString)
            } else {
                null
            }
        } catch (e: Exception) {
            FirebaseCrashlytics.getInstance().log("Persistence: Global Cache read failed for key: $key")
            FirebaseCrashlytics.getInstance().recordException(e)
            e.printStackTrace()
            null
        }
    }


    suspend fun isCacheValid(key: String): Boolean {
        val prefs = dataStore.data.firstOrNull() ?: return false
        val expiresAt = prefs[longPreferencesKey("cache_ttl_$key")] ?: return false
        return System.currentTimeMillis() < expiresAt
    }


    suspend fun invalidateCache(key: String) {
        dataStore.edit { prefs ->
            prefs.remove(stringPreferencesKey("cache_$key"))
            prefs.remove(longPreferencesKey("cache_ttl_$key"))
        }
    }

    suspend fun invalidateCaches(vararg keys: String) {
        dataStore.edit { prefs ->
            keys.forEach { key ->
                prefs.remove(stringPreferencesKey("cache_$key"))
                prefs.remove(longPreferencesKey("cache_ttl_$key"))
            }
        }
    }


    private val LAST_REVIEW_BF = stringPreferencesKey("last_review_bf")
    private val LAST_REVIEW_LN = stringPreferencesKey("last_review_ln")
    private val LAST_REVIEW_DN = stringPreferencesKey("last_review_dn")

    suspend fun setReviewed(mealTime: String, date: String) {
        val key = when (mealTime) {
            "BREAKFAST" -> LAST_REVIEW_BF
            "LUNCH" -> LAST_REVIEW_LN
            "DINNER" -> LAST_REVIEW_DN
            else -> return
        }
        dataStore.edit { it[key] = date }
    }

    suspend fun hasReviewed(mealTime: String, date: String): Boolean {
        val key = when (mealTime) {
            "BREAKFAST" -> LAST_REVIEW_BF
            "LUNCH" -> LAST_REVIEW_LN
            "DINNER" -> LAST_REVIEW_DN
            else -> return false
        }
        val prefs = dataStore.data.firstOrNull() ?: return false
        return prefs[key] == date
    }

    suspend fun saveManualServerUrl(url: String?) {
        dataStore.edit {
            if (url == null) it.remove(MANUAL_SERVER_URL)
            else it[MANUAL_SERVER_URL] = url
        }
    }

    fun getManualServerUrl(): Flow<String?> = dataStore.data.map {
        it[MANUAL_SERVER_URL]
    }

    suspend fun updateServerAllowedStatus(url: String, allowed: Boolean) {
        dataStore.edit { prefs ->
            val currentDisabled = prefs[DISABLED_SERVERS] ?: emptySet()
            val newDisabled = if (allowed) {
                currentDisabled - url
            } else {
                currentDisabled + url
            }
            prefs[DISABLED_SERVERS] = newDisabled
        }
    }

    fun getDisabledServers(): Flow<Set<String>> = dataStore.data.map {
        it[DISABLED_SERVERS] ?: emptySet()
    }
}