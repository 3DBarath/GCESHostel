package com.barath.gceshostel.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.barath.common.data.Admin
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

    fun updateAttendance(isPresent: Boolean) {
        dataStore.data.map {

            val jsonString = it[USER_DATA]
            if (jsonString.isNullOrEmpty()) null
            else {
                try {
                    val user = json.decodeFromString<User>(jsonString)
                    val updateUser = when (user) {
                        is Admin -> user.copy(attendance = isPresent)
                        is Student -> user.copy(attendance = isPresent)
                        else -> user
                    }
                    saveUser(updateUser)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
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