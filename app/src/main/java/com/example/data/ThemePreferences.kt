package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.CineBoxThemeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cineBoxDataStore by preferencesDataStore(name = "cinebox_prefs")

class ThemePreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("selected_theme")
    private val adminModeKey = booleanPreferencesKey("admin_mode_enabled")
    private val profileNameKey = stringPreferencesKey("profile_name")
    private val profilePhotoUriKey = stringPreferencesKey("profile_photo_uri")

    val selectedTheme: Flow<CineBoxThemeStyle> = context.cineBoxDataStore.data.map { prefs ->
        CineBoxThemeStyle.fromId(prefs[themeKey])
    }

    val adminModeEnabled: Flow<Boolean> = context.cineBoxDataStore.data.map { prefs ->
        prefs[adminModeKey] ?: false
    }

    val profileName: Flow<String> = context.cineBoxDataStore.data.map { prefs ->
        prefs[profileNameKey] ?: "MovieBox User"
    }

    val profilePhotoUri: Flow<String?> = context.cineBoxDataStore.data.map { prefs ->
        prefs[profilePhotoUriKey]
    }

    suspend fun setTheme(style: CineBoxThemeStyle) {
        context.cineBoxDataStore.edit { prefs ->
            prefs[themeKey] = style.id
        }
    }

    suspend fun setAdminMode(enabled: Boolean) {
        context.cineBoxDataStore.edit { prefs ->
            prefs[adminModeKey] = enabled
        }
    }

    suspend fun setProfileName(name: String) {
        context.cineBoxDataStore.edit { prefs ->
            prefs[profileNameKey] = name.trim().ifEmpty { "MovieBox User" }
        }
    }

    suspend fun setProfilePhotoUri(uri: String?) {
        context.cineBoxDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(profilePhotoUriKey)
            } else {
                prefs[profilePhotoUriKey] = uri
            }
        }
    }
}
