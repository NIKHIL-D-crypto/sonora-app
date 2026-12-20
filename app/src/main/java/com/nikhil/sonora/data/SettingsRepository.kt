package com.nikhil.sonora.data

import android.content.Context
import com.nikhil.sonora.domain.AppSettings
import com.nikhil.sonora.domain.MIN_SONG_SECONDS_OPTIONS
import com.nikhil.sonora.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The app's settings, saved on the phone. One shared copy, so the theme in the activity and
 * the library filter in the ViewModel always see the same values.
 */
class SettingsRepository private constructor(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("sonora_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    @Synchronized
    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        if (updated == _settings.value) return
        _settings.value = updated
        save(updated)
    }

    private fun load(): AppSettings {
        val defaults = AppSettings()
        val themeMode = try {
            ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: defaults.themeMode.name)
        } catch (e: IllegalArgumentException) {
            defaults.themeMode
        }
        val minSeconds = prefs.getInt(KEY_MIN_SECONDS, defaults.minSongSeconds)
        return AppSettings(
            themeMode = themeMode,
            dynamicColor = prefs.getBoolean(KEY_DYNAMIC, defaults.dynamicColor),
            minSongSeconds = if (minSeconds in MIN_SONG_SECONDS_OPTIONS) minSeconds else defaults.minSongSeconds,
            hideRecordings = prefs.getBoolean(KEY_HIDE_RECORDINGS, defaults.hideRecordings),
            shownFolders = prefs.getStringSet(KEY_SHOWN, null)?.toSet().orEmpty(),
            hiddenFolders = prefs.getStringSet(KEY_HIDDEN, null)?.toSet().orEmpty(),
        )
    }

    private fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME, settings.themeMode.name)
            .putBoolean(KEY_DYNAMIC, settings.dynamicColor)
            .putInt(KEY_MIN_SECONDS, settings.minSongSeconds)
            .putBoolean(KEY_HIDE_RECORDINGS, settings.hideRecordings)
            .putStringSet(KEY_SHOWN, settings.shownFolders.toSet())
            .putStringSet(KEY_HIDDEN, settings.hiddenFolders.toSet())
            .apply()
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_DYNAMIC = "dynamic_color"
        private const val KEY_MIN_SECONDS = "min_song_seconds"
        private const val KEY_HIDE_RECORDINGS = "hide_recordings"
        private const val KEY_SHOWN = "shown_folders"
        private const val KEY_HIDDEN = "hidden_folders"

        @Volatile
        private var instance: SettingsRepository? = null

        fun get(context: Context): SettingsRepository =
            instance ?: synchronized(this) {
                instance ?: SettingsRepository(context).also { instance = it }
            }
    }
}
