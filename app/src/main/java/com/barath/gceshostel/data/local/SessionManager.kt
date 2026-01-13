package com.barath.gceshostel.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.barath.gceshostel.data.local.model.*
import com.barath.gceshostel.domain.data.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionManager @Inject constructor(private val dataStore: DataStore<Preferences>) {
    private val json = Json {
        ignoreUnknownKeys = true
        classDiscriminator = "type"
        serializersModule = SerializersModule {
            polymorphic(UserDto::class) {
                subclass(StudentDto::class, StudentDto.serializer())
                subclass(StaffDto::class, StaffDto.serializer())
                subclass(AdminDto::class, AdminDto.serializer())
            }
        }
    }

    suspend fun saveUser(user: User) {
        val dto = user.toDto()
        val jsonString = json.encodeToString(UserDto.serializer(), dto)
        dataStore.edit {
            it[stringPreferencesKey("user_data")] = jsonString
            it[stringPreferencesKey("islogged")] = "true"
        }
    }

    fun isLogged(): Flow<Boolean> = dataStore.data.map {
        val string = it[stringPreferencesKey("islogged")]
        if (string.isNullOrEmpty()) false
        else true
    }

    fun getUser(): Flow<User?> = dataStore.data.map {
        val jsonString = it[stringPreferencesKey("user_data")]
        if (jsonString.isNullOrEmpty()) null
        else {
            try {
                val dto = json.decodeFromString<UserDto>(jsonString)
                dto.toDomain()
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }
}