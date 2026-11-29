package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "goalzone_prefs")

class UserPreferencesStore(private val context: Context) {
    private val langKey = stringPreferencesKey("preferred_language")
    private val darkKey = booleanPreferencesKey("dark_mode")
    private val showFavoriteSectionKey = booleanPreferencesKey("home_show_fav")
    private val showStandingsSectionKey = booleanPreferencesKey("home_show_standings")
    private val showTransfersSectionKey = booleanPreferencesKey("home_show_transfers")
    private val showVideosSectionKey = booleanPreferencesKey("home_show_videos")

    val languageFlow: Flow<String> = context.dataStore.data.map { it[langKey] ?: "ar" }
    val darkModeFlow: Flow<Boolean> = context.dataStore.data.map { it[darkKey] ?: true }
    val homeSectionsFlow: Flow<HomeSectionPrefs> = context.dataStore.data.map { prefs ->
        HomeSectionPrefs(
            showFavoriteTeam = prefs[showFavoriteSectionKey] ?: true,
            showStandings = prefs[showStandingsSectionKey] ?: true,
            showTransfers = prefs[showTransfersSectionKey] ?: true,
            showVideos = prefs[showVideosSectionKey] ?: true
        )
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[langKey] = if (lang == "en") "en" else "ar" }
    }

    suspend fun setDarkMode(dark: Boolean) {
        context.dataStore.edit { it[darkKey] = dark }
    }

    suspend fun updateHomeSections(prefs: HomeSectionPrefs) {
        context.dataStore.edit {
            it[showFavoriteSectionKey] = prefs.showFavoriteTeam
            it[showStandingsSectionKey] = prefs.showStandings
            it[showTransfersSectionKey] = prefs.showTransfers
            it[showVideosSectionKey] = prefs.showVideos
        }
    }
}

data class HomeSectionPrefs(
    val showFavoriteTeam: Boolean = true,
    val showStandings: Boolean = true,
    val showTransfers: Boolean = true,
    val showVideos: Boolean = true
)
