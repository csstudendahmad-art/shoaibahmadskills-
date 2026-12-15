package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ImageModelOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "lumen_studio_prefs")

class ApiPreferences(private val context: Context) {

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val IMAGE_MODEL = stringPreferencesKey("image_model")
        val KEY_VERIFIED = booleanPreferencesKey("key_verified")
        val GAME_HIGH_SCORE = intPreferencesKey("game_high_score")
    }

    val apiKey: Flow<String> = context.studioDataStore.data.map { prefs ->
        prefs[Keys.GEMINI_API_KEY].orEmpty()
    }

    val isKeyVerified: Flow<Boolean> = context.studioDataStore.data.map { prefs ->
        prefs[Keys.KEY_VERIFIED] ?: false
    }

    val selectedImageModel: Flow<ImageModelOption> = context.studioDataStore.data.map { prefs ->
        ImageModelOption.fromId(prefs[Keys.IMAGE_MODEL])
    }

    val gameHighScore: Flow<Int> = context.studioDataStore.data.map { prefs ->
        prefs[Keys.GAME_HIGH_SCORE] ?: 0
    }

    suspend fun saveApiKey(key: String, verified: Boolean) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.GEMINI_API_KEY] = key.trim()
            prefs[Keys.KEY_VERIFIED] = verified
        }
    }

    suspend fun clearApiKey() {
        context.studioDataStore.edit { prefs ->
            prefs.remove(Keys.GEMINI_API_KEY)
            prefs[Keys.KEY_VERIFIED] = false
        }
    }

    suspend fun saveImageModel(model: ImageModelOption) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.IMAGE_MODEL] = model.modelId
        }
    }

    suspend fun updateHighScoreIfHigher(score: Int) {
        context.studioDataStore.edit { prefs ->
            val current = prefs[Keys.GAME_HIGH_SCORE] ?: 0
            if (score > current) {
                prefs[Keys.GAME_HIGH_SCORE] = score
            }
        }
    }
}
