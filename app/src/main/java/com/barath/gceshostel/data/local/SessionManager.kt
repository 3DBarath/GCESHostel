package com.barath.gceshostel.data.local

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.common.dto.WeeklyMenuDto
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionManager @Inject constructor(val dataStore: DataStore<Preferences>) {

    private val IS_LOGGED = booleanPreferencesKey("islogged")
    private val USER_DATA = stringPreferencesKey("user_data")
    private val JWT_TOKEN = stringPreferencesKey("jwt_token")
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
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
    
    // Refresh Token Storage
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
        // Helper to get user ID from stored user data
        return getUser().firstOrNull()?.id
    }

    private val ONBOARDING_TOKEN = stringPreferencesKey("onboarding_token")
    suspend fun saveOnboardingToken(token: String) {
        Log.d("SESSION_DEBUG", "Saving Token: '$token'") // <--- CHECK THIS LOG
        try {
            dataStore.edit { prefs ->
                prefs[ONBOARDING_TOKEN] = token
            }
            Log.d("SESSION_DEBUG", "Token Saved Successfully")
        } catch (e: Exception) {
            Log.e("SESSION_DEBUG", "Failed to save token", e)
        }
    }

    suspend fun getOnboardingToken(): String? {
        val token = dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    Log.e("SESSION_DEBUG", "DataStore read error", exception)
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { prefs -> prefs[ONBOARDING_TOKEN] }
            .first()

        Log.d("SESSION_DEBUG", "Retrieved Token: '$token'") // <--- CHECK THIS LOG
        return token
    }

    suspend fun saveUser(user: User) {
        val jsonString = json.encodeToString<User>(user)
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
                val user = json.decodeFromString<User>(jsonString)
                val updateUser = when (user) {
                    is Student -> user.copy(attendance = isPresent)
                    else -> user
                }
                it[USER_DATA] = json.encodeToString<User>(updateUser)
                //saveUser(updateUser)//
            } catch (e: Exception) {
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
                    //saveUser(updatedUser)//
                }
            } catch (e: Exception) {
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
                e.printStackTrace()
                null
            }
        }
    }

    /**
     * Update user disable status (called when admin disables/enables user or when status changes)
     */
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
                e.printStackTrace()
            }
        }
    }

    /**
     * Check if user is enabled
     */
    fun isUserEnabled(): Flow<Boolean> = dataStore.data.map {
        val jsonString = it[USER_DATA]
        if (jsonString != null) {
            try {
                val user = json.decodeFromString<User>(jsonString)
                if (user is Student) user.isEnabled else true
            } catch (e: Exception) {
                e.printStackTrace()
                true
            }
        } else {
            true
        }
    }

    /**
     * Get disabled until timestamp
     */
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

    /**
     * Get disable reason
     */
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

    // Menu Caching
    private val WEEKLY_MENU_DATA = stringPreferencesKey("weekly_menu_data")
    private val MENU_NEEDS_UPDATE = booleanPreferencesKey("menu_needs_update")

    suspend fun saveWeeklyMenu(menu: List<WeeklyMenuDto>) {
        try {
            val jsonString = json.encodeToString(menu)
            dataStore.edit {
                it[WEEKLY_MENU_DATA] = jsonString
                it[MENU_NEEDS_UPDATE] = false // Menu is fresh
            }
        } catch (e: Exception) {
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
        it[MENU_NEEDS_UPDATE] ?: true // Default to true so we fetch on first run if preference is missing
    }

    // Analytics Caching
    private val ANALYTICS_DATA = stringPreferencesKey("analytics_data")

    suspend fun saveAnalytics(analytics: List<com.barath.common.dto.FoodAnalyticsDTO>) {
        try {
            val jsonString = json.encodeToString(analytics)
            dataStore.edit {
                it[ANALYTICS_DATA] = jsonString
            }
        } catch (e: Exception) {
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

    // Weekly Plan Caching
    private val WEEKLY_PLAN_DATA = stringPreferencesKey("weekly_plan_data")

    suspend fun saveWeeklyPlan(plan: com.barath.common.dto.WeeklyDietPlanRequest) {
        try {
            val jsonString = json.encodeToString(plan)
            dataStore.edit {
                it[WEEKLY_PLAN_DATA] = jsonString
            }
        } catch (e: Exception) {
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
                e.printStackTrace()
                null
            }
        }
    }

    // ================== Generic Cache Utilities with TTL ==================

    /**
     * Save any serializable data to cache with TTL (Time-To-Live)
     * @param key Cache key
     * @param data Data to cache (must be serializable)
     * @param ttlMinutes Cache lifetime in minutes (default: 60)
     */
    suspend inline fun <reified T> saveCache(key: String, data: T, ttlMinutes: Int = 60) {
        try {
            val jsonString = json.encodeToString(data)
            val expiresAt = System.currentTimeMillis() + (ttlMinutes * 60 * 1000)

            dataStore.edit { prefs ->
                prefs[stringPreferencesKey("cache_$key")] = jsonString
                prefs[longPreferencesKey("cache_ttl_$key")] = expiresAt
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Retrieve cached data if valid (not expired)
     * @return Flow of cached data or null if expired/missing
     */
    inline fun <reified T> getCache(key: String): Flow<T?> = dataStore.data.map { prefs ->
        try {
            val jsonString = prefs[stringPreferencesKey("cache_$key")] ?: return@map null
            val expiresAt = prefs[longPreferencesKey("cache_ttl_$key")] ?: return@map null

            if (System.currentTimeMillis() < expiresAt) {
                json.decodeFromString<T>(jsonString)
            } else {
                null // Cache expired
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Check if cache is valid (exists and not expired)
     */
    suspend fun isCacheValid(key: String): Boolean {
        val prefs = dataStore.data.firstOrNull() ?: return false
        val expiresAt = prefs[longPreferencesKey("cache_ttl_$key")] ?: return false
        return System.currentTimeMillis() < expiresAt
    }

    /**
     * Invalidate (remove) a specific cache entry
     */
    suspend fun invalidateCache(key: String) {
        dataStore.edit { prefs ->
            prefs.remove(stringPreferencesKey("cache_$key"))
            prefs.remove(longPreferencesKey("cache_ttl_$key"))
        }
    }

    /**
     * Invalidate multiple cache entries at once
     */
    suspend fun invalidateCaches(vararg keys: String) {
        dataStore.edit { prefs ->
            keys.forEach { key ->
                prefs.remove(stringPreferencesKey("cache_$key"))
                prefs.remove(longPreferencesKey("cache_ttl_$key"))
            }
        }
    }

    // ================== End Generic Cache Utilities ==================

    // Review Tracking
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
}