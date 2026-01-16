package com.barath.gceshostel.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.barath.common.data.Student
import com.barath.common.data.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionManager @Inject constructor(private val dataStore: DataStore<Preferences>) {

    private val IS_LOGGED = booleanPreferencesKey("islogged")
    private val USER_DATA = stringPreferencesKey("user_data")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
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
                val user = json.decodeFromString<User>(jsonString)
                val updateUser = when (user) {
                    is Student -> user.copy(attendance = isPresent)
                    else -> user
                }
                it[USER_DATA] = json.encodeToString(updateUser)
//                saveUser(updateUser)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun updateEgg(isEgg: Boolean, isAlwaysEgg: Boolean) {
        dataStore.edit {
            val jsonString = it[USER_DATA] ?: return@edit
            try {
                val user = json.decodeFromString<User>(jsonString)
                val updateUser = when (user) {
                    is Student -> user.copy(is_egg = isEgg, is_always_egg = isAlwaysEgg)
                    else -> user
                }
//                saveUser(updateUser)
                it[USER_DATA] = json.encodeToString(updateUser)
            } catch (e: Exception) {
                e.printStackTrace()

            }
        }
    }

    suspend fun updateChicken(isChicken: Boolean, isAlwaysChicken: Boolean) {
        dataStore.edit {
            val jsonString = it[USER_DATA] ?: return@edit
            try {
                val user = json.decodeFromString<User>(jsonString)
                val updateUser = when (user) {
                    is Student -> user.copy(is_chicken = isChicken, is_always_chicken = isAlwaysChicken)
                    else -> user
                }
//                    saveUser(updateUser)
                it[USER_DATA] = json.encodeToString(updateUser)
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

    suspend fun logout() {
        dataStore.edit { it.clear() }
    }
}