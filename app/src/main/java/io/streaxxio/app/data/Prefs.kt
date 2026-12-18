package io.streaxxio.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "streaxxio_prefs")

enum class AnimeAudio(val label: String) {
    DUBBED("Dubbed"), SUBBED("Subbed"), BOTH("Both")
}

enum class ThemeChoice(val label: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark")
}

object Prefs {
    private val KEY_THEME = stringPreferencesKey("theme")
    private val KEY_ANIME_AUDIO = stringPreferencesKey("anime_audio")

    fun theme(context: Context): Flow<ThemeChoice> =
        context.dataStore.data.map { p ->
            runCatching { ThemeChoice.valueOf(p[KEY_THEME] ?: "") }.getOrDefault(ThemeChoice.SYSTEM)
        }

    suspend fun setTheme(context: Context, value: ThemeChoice) {
        context.dataStore.edit { it[KEY_THEME] = value.name }
    }

    fun animeAudio(context: Context): Flow<AnimeAudio> =
        context.dataStore.data.map { p ->
            runCatching { AnimeAudio.valueOf(p[KEY_ANIME_AUDIO] ?: "") }.getOrDefault(AnimeAudio.DUBBED)
        }

    suspend fun setAnimeAudio(context: Context, value: AnimeAudio) {
        context.dataStore.edit { it[KEY_ANIME_AUDIO] = value.name }
    }

    suspend fun themeNow(context: Context): ThemeChoice = theme(context).first()
    suspend fun animeAudioNow(context: Context): AnimeAudio = animeAudio(context).first()
}
