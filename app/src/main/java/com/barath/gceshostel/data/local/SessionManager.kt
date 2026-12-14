package com.barath.gceshostel.data.local

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.barath.common.data.Staff
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.common.dto.WeeklyMenuDto
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.*
import kotlinx.serialization.json.*
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionManager @Inject constructor(
    val dataStore: DataStore<Preferences>,
    @dagger.hilt.android.qualifiers.ApplicationContext context: Context
) {
    // Keystore corruption wipes tokens unrecoverably: mark expiry (not bare logout)
    // so a cold start shows SessionExpired. Skipped on fresh installs (no tokens lost).
    private val encryptedTokenStore = EncryptedTokenStore(context) {
        scope.launch { expireSession() }
    }

    private val IS_LOGGED = booleanPreferencesKey("is_logged") // Standardize the naming while we are at it.
    private val USER_DATA = stringPreferencesKey("user_data")
    private val JWT_TOKEN = stringPreferencesKey("jwt_token")
    private val MANUAL_SERVER_URL = stringPreferencesKey("manual_server_url")
    private val DISABLED_SERVERS = stringSetPreferencesKey("disabled_servers")

    // Normalized User Data Keys to avoid full JSON re-serialization
    private val USER_ID = stringPreferencesKey("user_id")
    private val USER_ATTENDANCE = booleanPreferencesKey("user_attendance")
    private val USER_ENABLED = booleanPreferencesKey("user_enabled")
    private val USER_YEAR = intPreferencesKey("user_year")
    private val USER_ADMIN_LEVEL = stringPreferencesKey("user_admin_level")
    private val ONBOARDING_TOKEN = stringPreferencesKey("onboarding_token")
    private val LAST_PROFILE_FETCH_TIME = longPreferencesKey("last_profile_fetch_time")
    private val WEEKLY_MENU_FETCHED_AT = longPreferencesKey("weekly_menu_fetched_at")

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
        coerceInputValues = true
    }

    private val cachedToken = java.util.concurrent.atomic.AtomicReference<String?>(null)

    companion object {
        private val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
        @Deprecated("Use IST_ZONE", ReplaceWith("IST_ZONE"))
        private val IST_TIMEZONE = java.util.TimeZone.getTimeZone("Asia/Kolkata")
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        // Initialize the cached token from encrypted storage on startup
        cachedToken.set(encryptedTokenStore.getToken(EncryptedTokenStore.KEY_JWT))

        // One-time Data Migration: Extracts fields from USER_DATA into normalized keys
        scope.launch {
            migrateLegacyUserData()
        }
    }

    private suspend fun migrateLegacyUserData() {
        try {
            dataStore.edit { prefs ->
                val jsonString = prefs[USER_DATA] ?: return@edit
                val user = try { json.decodeFromString<User>(jsonString) } catch (e: Exception) { null } ?: return@edit
                
                // If the new keys aren't set yet, extract them from the JSON blob
                if (prefs[USER_ID] == null) prefs[USER_ID] = user.id
                
                if (user is Student) {
                    if (prefs[USER_ATTENDANCE] == null) prefs[USER_ATTENDANCE] = user.attendance
                    if (prefs[USER_ENABLED] == null) prefs[USER_ENABLED] = user.isEnabled
                    if (prefs[USER_YEAR] == null) prefs[USER_YEAR] = user.year
                    if (prefs[USER_ADMIN_LEVEL] == null) prefs[USER_ADMIN_LEVEL] = user.admin_level.name
                }
                
                // Also fix typo in old key if it exists
                if (prefs[booleanPreferencesKey("islogged")] != null && prefs[IS_LOGGED] == null) {
                    prefs[IS_LOGGED] = prefs[booleanPreferencesKey("islogged")] ?: false
                }
            }
        } catch (e: Exception) {
            runCatching {
                FirebaseCrashlytics.getInstance().log("SessionManager: Migration from legacy USER_DATA failed")
                FirebaseCrashlytics.getInstance().recordException(e)
            }
        }
    }

    suspend fun saveToken(token: String) {
        cachedToken.set(token)
        encryptedTokenStore.saveToken(EncryptedTokenStore.KEY_JWT, token)
    }

    suspend fun getToken(): String? {
        return cachedToken.get() ?: encryptedTokenStore.getToken(EncryptedTokenStore.KEY_JWT)?.also {
            cachedToken.set(it)
        }
    }

    fun getTokenSync(): String? {
        return cachedToken.get() ?: encryptedTokenStore.getToken(EncryptedTokenStore.KEY_JWT)?.also {
            cachedToken.set(it)
        }
    }


    private val REFRESH_TOKEN = stringPreferencesKey("refresh_token")

    suspend fun saveRefreshToken(token: String) {
        encryptedTokenStore.saveToken(EncryptedTokenStore.KEY_REFRESH, token)
    }

    suspend fun getRefreshToken(): String? {
        return encryptedTokenStore.getToken(EncryptedTokenStore.KEY_REFRESH)
    }

    suspend fun clearTokens() {
        cachedToken.set(null)
        encryptedTokenStore.removeToken(EncryptedTokenStore.KEY_JWT)
        encryptedTokenStore.removeToken(EncryptedTokenStore.KEY_REFRESH)
    }

    suspend fun clear() {
        cachedToken.set(null)
        dataStore.edit {
            it.clear()
        }
        encryptedTokenStore.clearAll()
    }

    // ── Session-expired flag (UI hint, not auth source-of-truth) ─────────────
    // Persisted so cold-start after a 401 still shows SessionExpired instead of bare Login.
    // True = last logout was due to expiry/revocation; false = manual logout or active session.
    private val SESSION_EXPIRED = booleanPreferencesKey("session_expired")

    fun isSessionExpired(): Flow<Boolean> = dataStore.data.map {
        it[SESSION_EXPIRED] ?: false
    }.distinctUntilChanged()

    suspend fun setSessionExpired(expired: Boolean) {
        dataStore.edit { it[SESSION_EXPIRED] = expired }
    }

    suspend fun clearSessionExpired() {
        dataStore.edit { it.remove(SESSION_EXPIRED) }
    }

    /** Expired/revoked session — clears creds and marks expiry flag so UI shows SessionExpired. */
    suspend fun expireSession() = logout(isExpired = true)

    suspend fun logout(isExpired: Boolean = false) {
        cachedToken.set(null)
        dataStore.edit { prefs ->
            prefs[IS_LOGGED] = false
            encryptedTokenStore.removeToken(EncryptedTokenStore.KEY_JWT)
            encryptedTokenStore.removeToken(EncryptedTokenStore.KEY_REFRESH)
            prefs.remove(JWT_TOKEN)
            prefs.remove(REFRESH_TOKEN)
            prefs.remove(USER_DATA)
            prefs.remove(USER_ID)
            prefs.remove(USER_ATTENDANCE)
            prefs.remove(USER_ENABLED)
            prefs.remove(USER_YEAR)
            prefs.remove(USER_ADMIN_LEVEL)
            prefs.remove(ONBOARDING_TOKEN)
            prefs.remove(LAST_PROFILE_FETCH_TIME)
            prefs.remove(ROOM_UPDATE_REQUIRED)
            prefs.remove(PHONE_REQUIRED)
            
            // Menu caches
            prefs.remove(WEEKLY_MENU_DATA)
            prefs.remove(WEEKLY_MENU_FETCHED_AT)
            prefs.remove(MENU_VERSION)
            prefs.remove(TOKEN_VERSION)
            prefs[MENU_NEEDS_UPDATE] = true
            
            // Other caches & user states
            prefs.remove(ANALYTICS_DATA)
            prefs.remove(WEEKLY_PLAN_DATA)
            prefs.remove(LAST_REVIEW_BF)
            prefs.remove(LAST_REVIEW_LN)
            prefs.remove(LAST_REVIEW_DN)
            
            // Dynamic cache & confirmation override keys
            val keysToRemove = prefs.asMap().keys.filter { key ->
                key.name.startsWith("cache_") || 
                key.name.startsWith("conf_")
            }
            keysToRemove.forEach { key ->
                prefs.remove(key)
            }
            // Persist expiry reason last — UI hint for next cold start.
            prefs[SESSION_EXPIRED] = isExpired
        }
    }

    suspend fun saveOnboardingToken(token: String) {
        if (com.barath.gceshostel.BuildConfig.DEBUG) Log.d("SESSION_DEBUG", "Saving Token: '[REDACTED]'")
        try {
            encryptedTokenStore.saveToken(EncryptedTokenStore.KEY_ONBOARDING, token)
            if (com.barath.gceshostel.BuildConfig.DEBUG) Log.d("SESSION_DEBUG", "Token Saved Successfully")
        } catch (e: Exception) {
            runCatching {
                FirebaseCrashlytics.getInstance().log("DataStore: Failed to save onboarding token")
                FirebaseCrashlytics.getInstance().recordException(e)
            }
            Log.e("SESSION_DEBUG", "Failed to save token", e)
        }
    }

    suspend fun getOnboardingToken(): String? {
        return try {
            val token = encryptedTokenStore.getToken(EncryptedTokenStore.KEY_ONBOARDING)
            if (com.barath.gceshostel.BuildConfig.DEBUG) Log.d("SESSION_DEBUG", "Retrieved Token: '[REDACTED]'")
            token
        } catch (e: Exception) {
            runCatching {
                FirebaseCrashlytics.getInstance().log("EncryptedStore: Read error while getting onboarding token")
                FirebaseCrashlytics.getInstance().recordException(e)
            }
            Log.e("SESSION_DEBUG", "EncryptedStore read error", e)
            null
        }
    }

    suspend fun saveLastProfileFetchedAt(timestamp: Long) {
        dataStore.edit { it[LAST_PROFILE_FETCH_TIME] = timestamp }
    }

    suspend fun getLastProfileFetchedAt(): Long {
        return dataStore.data.map { it[LAST_PROFILE_FETCH_TIME] }.firstOrNull() ?: 0L
    }

    suspend fun isProfileStale(ttlMillis: Long = 24 * 60 * 60 * 1000L): Boolean {
        val lastFetched = getLastProfileFetchedAt()
        return (System.currentTimeMillis() - lastFetched) > ttlMillis
    }

    suspend fun saveUser(user: User) {
        val jsonString = json.encodeToString(user)
        dataStore.edit {
            it[USER_DATA] = jsonString
            it[IS_LOGGED] = true
            it[SESSION_EXPIRED] = false
            it[USER_ID] = user.id
            if (user is Student) {
                it[USER_ATTENDANCE] = user.attendance
                it[USER_ENABLED] = user.isEnabled
                it[USER_YEAR] = user.year
                it[USER_ADMIN_LEVEL] = user.admin_level.name
            }
        }
    }

    fun isLogged(): Flow<Boolean> = dataStore.data.map {
        it[IS_LOGGED] ?: it[booleanPreferencesKey("islogged")] ?: false
    }.distinctUntilChanged()

    suspend fun updateAttendance(isPresent: Boolean) {
        dataStore.edit {
            it[USER_ATTENDANCE] = isPresent
            
            // Still update the JSON for consistency if needed by other systems
            val jsonString = it[USER_DATA] ?: return@edit
            try {
                val user = json.decodeFromString<User>(jsonString)
                val updatedUser = when (user) {
                    is Student -> user.copy(attendance = isPresent)
                    else -> user
                }
                it[USER_DATA] = json.encodeToString<User>(updatedUser)
            } catch (e: Exception) {
                runCatching {
                    FirebaseCrashlytics.getInstance().log("Persistence: Failed to update attendance state to $isPresent")
                    FirebaseCrashlytics.getInstance().recordException(e)
                }
                e.printStackTrace()
            }
        }
    }

    fun getUser(): Flow<User?> = dataStore.data.map {
        val jsonString = it[USER_DATA]
        if (jsonString.isNullOrEmpty()) null
        else {
            try {
                json.decodeFromString<User>(jsonString)
            } catch (e: Exception) {
                runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
                null
            }
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    suspend fun getUserId(): String? {
        return dataStore.data.map { it[USER_ID] }.firstOrNull() ?: getUser().firstOrNull()?.id
    }

    suspend fun updateUserDisableStatus(isEnabled: Boolean, disabledUntil: String?, reason: String?) {
        dataStore.edit { prefs ->
            prefs[USER_ENABLED] = isEnabled
            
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
                runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
            }
        }
    }


    suspend fun updateTokenSubscription(tokenId: String, isTaken: Boolean, isAlways: Boolean) {
        dataStore.edit { prefs ->
            val jsonString = prefs[USER_DATA] ?: return@edit
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) {
                    val newActive = user.active_tokens.toMutableList().apply {
                        if (isTaken) { if (!contains(tokenId)) add(tokenId) } else remove(tokenId)
                    }
                    val newPermanent = user.permanent_tokens.toMutableList().apply {
                        if (isAlways) { if (!contains(tokenId)) add(tokenId) } else remove(tokenId)
                    }
                    val updatedUser = user.copy(active_tokens = newActive, permanent_tokens = newPermanent)
                    prefs[USER_DATA] = json.encodeToString<User>(updatedUser)
                }
            } catch (e: Exception) {
                runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
            }
        }
    }

    suspend fun updateUserYear(newYear: Int) {
        dataStore.edit { prefs ->
            prefs[USER_YEAR] = newYear
            val jsonString = prefs[USER_DATA] ?: return@edit
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) {
                    val updatedUser = user.copy(year = newYear)
                    prefs[USER_DATA] = json.encodeToString<User>(updatedUser)
                    Log.d("SessionManager", "Updated user year to $newYear")
                }
            } catch (e: Exception) {
                runCatching {
                    FirebaseCrashlytics.getInstance().log("Persistence: Failed to update user year to $newYear")
                    FirebaseCrashlytics.getInstance().recordException(e)
                }
                e.printStackTrace()
            }
        }
    }

    suspend fun updateUserRole(newRole: com.barath.common.data.AdminLevel) {
        dataStore.edit { prefs ->
            prefs[USER_ADMIN_LEVEL] = newRole.name
            val jsonString = prefs[USER_DATA] ?: return@edit
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) {
                    val updatedUser = user.copy(admin_level = newRole)
                    prefs[USER_DATA] = json.encodeToString<User>(updatedUser)
                    Log.d("SessionManager", "Updated user role to $newRole")
                }
            } catch (e: Exception) {
                runCatching {
                    FirebaseCrashlytics.getInstance().log("Persistence: Failed to update user role to $newRole")
                    FirebaseCrashlytics.getInstance().recordException(e)
                }
                e.printStackTrace()
            }
        }
    }

    fun isUserEnabled(): Flow<Boolean> = dataStore.data.map {
        it[USER_ENABLED] ?: true
    }.distinctUntilChanged()

    fun getDisabledUntil(): Flow<String?> = dataStore.data.map {
        val jsonString = it[USER_DATA] ?: return@map null
        try {
            val user = json.decodeFromString<User>(jsonString)
            if (user is Student) user.disabledUntil else null
        } catch (e: Exception) {
            null
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    fun getDisableReason(): Flow<String?> = dataStore.data.map {
        val jsonString = it[USER_DATA] ?: return@map null
        try {
            val user = json.decodeFromString<User>(jsonString)
            if (user is Student) user.disableReason else null
        } catch (e: Exception) {
            null
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    // Set when the server says this student must give their room number before using the app.
    // Kept on disk so the requirement survives an app restart; the server enforces it regardless.
    private val ROOM_UPDATE_REQUIRED = booleanPreferencesKey("room_update_required")

    suspend fun setRoomUpdateRequired(required: Boolean) {
        dataStore.edit { it[ROOM_UPDATE_REQUIRED] = required }
    }

    fun isRoomUpdateRequired(): Flow<Boolean> = dataStore.data.map { it[ROOM_UPDATE_REQUIRED] ?: false }.distinctUntilChanged()

    // Set when the server says this student must give a mobile number before using the app.
    private val PHONE_REQUIRED = booleanPreferencesKey("phone_required")

    suspend fun setPhoneRequired(required: Boolean) {
        dataStore.edit { it[PHONE_REQUIRED] = required }
    }

    fun isPhoneRequired(): Flow<Boolean> = dataStore.data.map { it[PHONE_REQUIRED] ?: false }.distinctUntilChanged()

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
    }.distinctUntilChanged()

    fun getAppLockMessage(): Flow<String?> = dataStore.data.map {
        it[APP_LOCK_MESSAGE]
    }.distinctUntilChanged()



    private val WEEKLY_MENU_DATA = stringPreferencesKey("weekly_menu_data")
    private val MENU_NEEDS_UPDATE = booleanPreferencesKey("menu_needs_update")
    private val MENU_VERSION = intPreferencesKey("menu_version")
    private val TOKEN_VERSION = intPreferencesKey("token_version")

    suspend fun saveWeeklyMenu(menu: List<WeeklyMenuDto>, menuVersion: Int = 0) {
        try {
            val jsonString = json.encodeToString(menu)
            dataStore.edit {
                it[WEEKLY_MENU_DATA] = jsonString
                it[MENU_NEEDS_UPDATE] = false
                it[WEEKLY_MENU_FETCHED_AT] = System.currentTimeMillis()
                it[MENU_VERSION] = menuVersion
            }
        } catch (e: Exception) {
            runCatching {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to save weekly menu data")
                FirebaseCrashlytics.getInstance().recordException(e)
            }
            e.printStackTrace()
        }
    }

    suspend fun getLocalMenuVersion(): Int {
        return dataStore.data.map { it[MENU_VERSION] }.firstOrNull() ?: -1
    }

    suspend fun setLocalMenuVersion(version: Int) {
        dataStore.edit {
            it[MENU_VERSION] = version
        }
    }

    suspend fun getLocalTokenVersion(): Int {
        return dataStore.data.map { it[TOKEN_VERSION] }.firstOrNull() ?: -1
    }

    suspend fun setLocalTokenVersion(version: Int) {
        dataStore.edit {
            it[TOKEN_VERSION] = version
        }
    }

    fun getWeeklyMenu(): Flow<List<WeeklyMenuDto>?> = dataStore.data.map {
        val jsonString = it[WEEKLY_MENU_DATA]
        if (jsonString.isNullOrEmpty()) null
        else {
            try {
                json.decodeFromString<List<WeeklyMenuDto>>(jsonString)
            } catch (e: Exception) {
                runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
                null
            }
        }
    }.distinctUntilChanged()

    suspend fun setMenuUpdateNeeded(needed: Boolean) {
        dataStore.edit {
            it[MENU_NEEDS_UPDATE] = needed
        }
    }

    fun isMenuUpdateNeeded(): Flow<Boolean> = dataStore.data.map {
        it[MENU_NEEDS_UPDATE] ?: true
    }.distinctUntilChanged()

    suspend fun getWeeklyMenuFetchedAt(): Long {
        return dataStore.data.map { it[WEEKLY_MENU_FETCHED_AT] }.firstOrNull() ?: 0L
    }


    private val ANALYTICS_DATA = stringPreferencesKey("analytics_data")

    suspend fun saveAnalytics(analytics: List<com.barath.common.dto.FoodAnalyticsDTO>) {
        try {
            val jsonString = json.encodeToString(analytics)
            dataStore.edit {
                it[ANALYTICS_DATA] = jsonString
            }
        } catch (e: Exception) {
            runCatching {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to save food analytics data")
                FirebaseCrashlytics.getInstance().recordException(e)
            }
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
                runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
                null
            }
        }
    }.distinctUntilChanged()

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
            runCatching {
                FirebaseCrashlytics.getInstance().log("Persistence: Failed to save weekly diet plan")
                FirebaseCrashlytics.getInstance().recordException(e)
            }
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
                runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
                null
            }
        }
    }.distinctUntilChanged()


    suspend inline fun <reified T> saveCache(key: String, data: T, ttlMinutes: Int = 60) {
        try {
            val jsonString = json.encodeToString(data)
            val expiresAt = System.currentTimeMillis() + (ttlMinutes * 60 * 1000)

            dataStore.edit { prefs ->
                prefs[stringPreferencesKey("cache_$key")] = jsonString
                prefs[longPreferencesKey("cache_ttl_$key")] = expiresAt
            }
        } catch (e: Exception) {
            runCatching {
                FirebaseCrashlytics.getInstance().log("Persistence: Global Cache write failed for key: $key")
                FirebaseCrashlytics.getInstance().recordException(e)
            }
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
            runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
            null
        }
    }.distinctUntilChanged()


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

    suspend fun invalidateCachesByPrefix(prefix: String) {
        dataStore.edit { prefs ->
            val cacheKeyPrefix = "cache_$prefix"
            val ttlKeyPrefix = "cache_ttl_$prefix"
            val keysToRemove = prefs.asMap().keys.filter { 
                it.name.startsWith(cacheKeyPrefix) || it.name.startsWith(ttlKeyPrefix) 
            }
            keysToRemove.forEach { key ->
                prefs.remove(key)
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
    }.distinctUntilChanged()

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
    }.distinctUntilChanged()

    suspend fun saveConfirmedPlan(date: String, bf: Boolean, ln: Boolean, dn: Boolean) {
        dataStore.edit {
            it[booleanPreferencesKey("conf_bf_$date")] = bf
            it[booleanPreferencesKey("conf_ln_$date")] = ln
            it[booleanPreferencesKey("conf_dn_$date")] = dn
        }
    }

    /** Today's date (yyyy-MM-dd) in IST, shared by eligibility checks. */
    fun getTodayDateIST(): String = LocalDate.now(IST_ZONE).toString()

    /** Today's weekday name (e.g. "MONDAY") in IST, shared by eligibility checks. */
    fun getTodayDayIST(): String = LocalDate.now(IST_ZONE).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US).uppercase()

    suspend fun isEligibleToReview(mealTime: String, date: String, dayOfWeek: String): Boolean {
        val user = getUser().firstOrNull() ?: return false
        val prefs = dataStore.data.firstOrNull()
        return isEligibleToReview(user, date, dayOfWeek, mealTime, prefs)
    }

    /**
     * Reads the user + preferences once and computes eligibility for all three meals,
     * avoiding the repeated getUser()/dataStore reads that per-meal calls would incur.
     */
    suspend fun getMealEligibility(date: String, dayOfWeek: String): Map<String, Boolean> {
        val user = getUser().firstOrNull() ?: return emptyMap()
        val prefs = dataStore.data.firstOrNull()
        return mapOf(
            "BREAKFAST" to isEligibleToReview(user, date, dayOfWeek, "BREAKFAST", prefs),
            "LUNCH" to isEligibleToReview(user, date, dayOfWeek, "LUNCH", prefs),
            "DINNER" to isEligibleToReview(user, date, dayOfWeek, "DINNER", prefs)
        )
    }

    private suspend fun isEligibleToReview(
        user: User,
        date: String,
        dayOfWeek: String,
        mealTime: String,
        prefs: Preferences?
    ): Boolean {
        if (!user.permission.reviewCap.canPost) return false

        // 1. Check overall attendance only if user has attendance capability
        val hasAttendanceCap = user.permission.attendanceCap.canPost
        if (hasAttendanceCap) {
            if (prefs == null || prefs[USER_ATTENDANCE] == false) return false
        }

        // 2. Check token/meal plan status only if user has token booking capability
        val hasTokenBookingCap = user.permission.tokenCap.canPost
        if (hasTokenBookingCap) {
            // Check if there is a confirmed override for this specific date
            val confirmed = confirmedStatus(prefs, date, mealTime)
            if (confirmed != null) return confirmed

            // Fallback to weekly plan
            val weeklyPlanJson = prefs?.get(WEEKLY_PLAN_DATA) ?: return false
            return try {
                val plan = json.decodeFromString<com.barath.common.dto.WeeklyDietPlanRequest>(weeklyPlanJson)
                val dayMap = mapOf(
                    "MONDAY" to mapOf("BREAKFAST" to plan.mon_bf, "LUNCH" to plan.mon_ln, "DINNER" to plan.mon_dn),
                    "TUESDAY" to mapOf("BREAKFAST" to plan.tue_bf, "LUNCH" to plan.tue_ln, "DINNER" to plan.tue_dn),
                    "WEDNESDAY" to mapOf("BREAKFAST" to plan.wed_bf, "LUNCH" to plan.wed_ln, "DINNER" to plan.wed_dn),
                    "THURSDAY" to mapOf("BREAKFAST" to plan.thu_bf, "LUNCH" to plan.thu_ln, "DINNER" to plan.thu_dn),
                    "FRIDAY" to mapOf("BREAKFAST" to plan.fri_bf, "LUNCH" to plan.fri_ln, "DINNER" to plan.fri_dn),
                    "SATURDAY" to mapOf("BREAKFAST" to plan.sat_bf, "LUNCH" to plan.sat_ln, "DINNER" to plan.sat_dn),
                    "SUNDAY" to mapOf("BREAKFAST" to plan.sun_bf, "LUNCH" to plan.sun_ln, "DINNER" to plan.sun_dn)
                )
                dayMap[dayOfWeek.uppercase()]?.get(mealTime.uppercase()) ?: false
            } catch (e: Exception) {
                false
            }
        }

        return true
    }

    private fun confirmedStatus(prefs: Preferences?, date: String, mealTime: String): Boolean? {
        if (prefs == null) return null
        val suffix = when (mealTime.uppercase()) {
            "BREAKFAST" -> "bf"
            "LUNCH" -> "ln"
            "DINNER" -> "dn"
            else -> return null
        }
        return prefs[booleanPreferencesKey("conf_${suffix}_$date")]
    }

    fun clearMenuCacheNonBlocking() {
        scope.launch {
            clearMenuCache()
        }
    }

    suspend fun clearMenuCache() {
        dataStore.edit {
            it.remove(WEEKLY_MENU_DATA)
            it.remove(WEEKLY_MENU_FETCHED_AT)
            it.remove(MENU_VERSION)
            it[MENU_NEEDS_UPDATE] = true
        }
    }

    fun invalidateStudentCacheNonBlocking() {
        scope.launch {
            invalidateCachesByPrefix("students_")
        }
    }

    private val DAILY_CONFIRM_COUNT = intPreferencesKey("daily_confirm_count")
    private val DAILY_CONFIRM_DATE = stringPreferencesKey("daily_confirm_date")
    private val WEEKLY_CONFIRM_COUNT = intPreferencesKey("weekly_confirm_count")
    private val WEEKLY_CONFIRM_DATE = stringPreferencesKey("weekly_confirm_date")

    fun getDailyConfirmCountFlow(): Flow<Int> = dataStore.data.map { prefs ->
        val date = prefs[DAILY_CONFIRM_DATE]
        val today = java.time.LocalDate.now().toString()
        if (date == today) {
            prefs[DAILY_CONFIRM_COUNT] ?: 0
        } else {
            0
        }
    }.distinctUntilChanged()

    suspend fun incrementDailyConfirmCount() {
        val today = java.time.LocalDate.now().toString()
        dataStore.edit { prefs ->
            val date = prefs[DAILY_CONFIRM_DATE]
            if (date == today) {
                val current = prefs[DAILY_CONFIRM_COUNT] ?: 0
                prefs[DAILY_CONFIRM_COUNT] = current + 1
            } else {
                prefs[DAILY_CONFIRM_DATE] = today
                prefs[DAILY_CONFIRM_COUNT] = 1
            }
        }
    }

    fun getWeeklyConfirmCountFlow(): Flow<Int> = dataStore.data.map { prefs ->
        val date = prefs[WEEKLY_CONFIRM_DATE]
        val today = java.time.LocalDate.now().toString()
        if (date == today) {
            prefs[WEEKLY_CONFIRM_COUNT] ?: 0
        } else {
            0
        }
    }.distinctUntilChanged()

    suspend fun incrementWeeklyConfirmCount() {
        val today = java.time.LocalDate.now().toString()
        dataStore.edit { prefs ->
            val date = prefs[WEEKLY_CONFIRM_DATE]
            if (date == today) {
                val current = prefs[WEEKLY_CONFIRM_COUNT] ?: 0
                prefs[WEEKLY_CONFIRM_COUNT] = current + 1
            } else {
                prefs[WEEKLY_CONFIRM_DATE] = today
                prefs[WEEKLY_CONFIRM_COUNT] = 1
            }
        }
    }
}