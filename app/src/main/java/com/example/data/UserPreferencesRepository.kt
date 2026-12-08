package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dukaanPrefs: DataStore<Preferences> by preferencesDataStore(name = "dukaan_prefs")

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val INCLUDE_SAMPLE_METRICS = booleanPreferencesKey("include_sample_metrics")
    }

    val languageFlow: Flow<AppLanguage> = context.dukaanPrefs.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE])
    }

    val darkModeFlow: Flow<Boolean> = context.dukaanPrefs.data.map { prefs ->
        prefs[Keys.DARK_MODE] ?: true
    }

    val includeSampleMetricsFlow: Flow<Boolean> = context.dukaanPrefs.data.map { prefs ->
        prefs[Keys.INCLUDE_SAMPLE_METRICS] ?: false
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dukaanPrefs.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setDarkMode(darkMode: Boolean) {
        context.dukaanPrefs.edit { prefs ->
            prefs[Keys.DARK_MODE] = darkMode
        }
    }

    suspend fun setIncludeSampleMetrics(include: Boolean) {
        context.dukaanPrefs.edit { prefs ->
            prefs[Keys.INCLUDE_SAMPLE_METRICS] = include
        }
    }
}
