package com.example.keyboxstudio.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.keyboxstudio.model.ConfigProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.profileDataStore by preferencesDataStore(name = "keybox_profiles_prefs")

class ProfileStorage(private val context: Context) {

    companion object {
        private val KEY_PROFILES_JSON = stringPreferencesKey("profiles_json")
    }

    val profilesFlow: Flow<List<ConfigProfile>> = context.profileDataStore.data.map { prefs ->
        val raw = prefs[KEY_PROFILES_JSON] ?: return@map emptyList()
        decodeProfiles(raw)
    }

    suspend fun saveProfiles(profiles: List<ConfigProfile>) {
        val rawJson = encodeProfiles(profiles)
        context.profileDataStore.edit { prefs ->
            prefs[KEY_PROFILES_JSON] = rawJson
        }
    }

    fun encodeProfiles(profiles: List<ConfigProfile>): String {
        val jsonArray = JSONArray().apply {
            profiles.forEach { put(it.toJson()) }
        }
        return jsonArray.toString(2)
    }

    fun decodeProfiles(rawJson: String): List<ConfigProfile> {
        return try {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    add(ConfigProfile.fromJson(array.getJSONObject(i)))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}