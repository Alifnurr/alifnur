package com.example.core

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

val Context.uogDataStore: DataStore<Preferences> by preferencesDataStore(name = "uog_feedback_prefs")

object PrefKeys {
    val LANGUAGE_CODE = stringPreferencesKey("language_code")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val DARK_MODE = booleanPreferencesKey("dark_mode")
}

data class LocalAppPrefs(
    val languageCode: String = "en",
    val onboardingCompleted: Boolean = false,
    val darkMode: Boolean = false
)

class PreferencesManager(private val context: Context) {
    val prefsFlow: Flow<LocalAppPrefs> = context.uogDataStore.data.map { prefs ->
        LocalAppPrefs(
            languageCode = prefs[PrefKeys.LANGUAGE_CODE] ?: "en",
            onboardingCompleted = prefs[PrefKeys.ONBOARDING_COMPLETED] ?: false,
            darkMode = prefs[PrefKeys.DARK_MODE] ?: false
        )
    }

    suspend fun setLanguage(languageCode: String) {
        val sanitized = if (languageCode == "am") "am" else "en"
        context.uogDataStore.edit { it[PrefKeys.LANGUAGE_CODE] = sanitized }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.uogDataStore.edit { it[PrefKeys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.uogDataStore.edit { it[PrefKeys.DARK_MODE] = enabled }
    }
}

fun Context.createLocalizedContext(languageCode: String): Context {
    val locale = if (languageCode == "am") Locale.forLanguageTag("am-ET") else Locale.ENGLISH
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    val configContext = createConfigurationContext(config)
    return object : ContextWrapper(this) {
        override fun getResources(): Resources = configContext.resources
        override fun getAssets(): AssetManager = configContext.assets
    }
}
