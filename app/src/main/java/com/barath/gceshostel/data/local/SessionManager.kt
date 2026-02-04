package com.barath.gceshostel.data.local

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.common.dto.WeeklyMenuDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionManager @Inject constructor(private val dataStore: DataStore<Preferences>) {

    private val IS_LOGGED = booleanPreferencesKey("islogged")
    private val USER_DATA = stringPreferencesKey("user_data")
    private val JWT_TOKEN = stringPreferencesKey("jwt_token")
    private val json = Json {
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

    suspend fun logout() {
        dataStore.edit { it.clear() }
    }
    suspend fun getUserId(): String? {
        val prefs = dataStore.data.firstOrNull() ?: return null
        val jsonString = prefs[USER_DATA] ?: return null
        return try {
            val user = json.decodeFromString<User>(jsonString)
            user.id
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}