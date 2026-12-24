package com.kkirankumarrr.tamilcatalogue

import android.content.Context
import android.content.SharedPreferences

data class ViewedItem(
    val id: Int,
    val title: String,
    val mediaType: String, // "movie" or "tv"
    val language: String,
    val genreIds: List<Int>,
)

/**
 * Stores user settings (TMDB API key, row toggles) and lightweight local viewing
 * history so the home screen can suggest titles matching the language and genre
 * of what the user views.
 */
class TasteTracker(context: Context?) {
    private val prefs: SharedPreferences? =
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var tmdbApiKey: String
        get() = prefs?.getString(KEY_TMDB_API_KEY, "")?.trim().orEmpty()
        set(value) {
            prefs?.edit()?.putString(KEY_TMDB_API_KEY, value.trim())?.apply()
        }

    var includeEnglish: Boolean
        get() = prefs?.getBoolean(KEY_INCLUDE_ENGLISH, true) ?: true
        set(value) {
            prefs?.edit()?.putBoolean(KEY_INCLUDE_ENGLISH, value)?.apply()
        }

    var showPersonalized: Boolean
        get() = prefs?.getBoolean(KEY_SHOW_PERSONALIZED, true) ?: true
        set(value) {
            prefs?.edit()?.putBoolean(KEY_SHOW_PERSONALIZED, value)?.apply()
        }

    var delegateLinks: Boolean
        get() = prefs?.getBoolean(KEY_DELEGATE_LINKS, true) ?: true
        set(value) {
            prefs?.edit()?.putBoolean(KEY_DELEGATE_LINKS, value)?.apply()
        }

    var preferredProviders: String
        get() = prefs?.getString(KEY_PREFERRED_PROVIDERS, "")?.trim().orEmpty()
        set(value) {
            prefs?.edit()?.putString(KEY_PREFERRED_PROVIDERS, value.trim())?.apply()
        }

    fun recordView(
        id: Int,
        title: String,
        mediaType: String,
        language: String?,
        genreIds: List<Int>,
    ) {
        val p = prefs ?: return
        val cleanLang = language?.lowercase()?.takeIf { it.isNotBlank() } ?: "ta"

        val langCounts = loadCounts(KEY_LANG_COUNTS)
        langCounts[cleanLang] = (langCounts[cleanLang] ?: 0) + 1

        val genreCounts = loadCounts(KEY_GENRE_COUNTS)
        for (gid in genreIds) {
            val k = gid.toString()
            genreCounts[k] = (genreCounts[k] ?: 0) + 1
        }

        p.edit()
            .putInt(KEY_LAST_ID, id)
            .putString(KEY_LAST_TITLE, title)
            .putString(KEY_LAST_TYPE, mediaType)
            .putString(KEY_LAST_LANG, cleanLang)
            .putString(KEY_LAST_GENRES, genreIds.joinToString(","))
            .putString(KEY_LANG_COUNTS, serializeCounts(langCounts))
            .putString(KEY_GENRE_COUNTS, serializeCounts(genreCounts))
            .apply()
    }

    fun getLastViewed(): ViewedItem? {
        val p = prefs ?: return null
        val id = p.getInt(KEY_LAST_ID, 0)
        if (id <= 0) return null
        val title = p.getString(KEY_LAST_TITLE, null) ?: return null
        val type = p.getString(KEY_LAST_TYPE, "movie") ?: "movie"
        val lang = p.getString(KEY_LAST_LANG, "ta") ?: "ta"
        val genres = p.getString(KEY_LAST_GENRES, "")
            .orEmpty()
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
        return ViewedItem(id, title, type, lang, genres)
    }

    fun getTopLanguage(): String {
        val counts = loadCounts(KEY_LANG_COUNTS)
        return counts.maxByOrNull { it.value }?.key ?: "ta"
    }

    fun getTopGenreId(): Int? {
        val counts = loadCounts(KEY_GENRE_COUNTS)
        return counts.maxByOrNull { it.value }?.key?.toIntOrNull()
    }

    fun getSummary(): String {
        val last = getLastViewed() ?: return "No viewing history yet. Open any movie or show to personalize your home screen."
        val topLang = TmdbLookup.languageLabel(getTopLanguage())
        val topGenre = getTopGenreId()?.let { TmdbLookup.genreLabel(it, last.mediaType == "tv") } ?: "Any"
        return "Last viewed: ${last.title}\nPreferred language: $topLang\nTop genre: $topGenre"
    }

    fun clearHistory() {
        prefs?.edit()
            ?.remove(KEY_LAST_ID)
            ?.remove(KEY_LAST_TITLE)
            ?.remove(KEY_LAST_TYPE)
            ?.remove(KEY_LAST_LANG)
            ?.remove(KEY_LAST_GENRES)
            ?.remove(KEY_LANG_COUNTS)
            ?.remove(KEY_GENRE_COUNTS)
            ?.apply()
    }

    private fun loadCounts(key: String): MutableMap<String, Int> {
        val raw = prefs?.getString(key, "").orEmpty()
        val result = mutableMapOf<String, Int>()
        if (raw.isBlank()) return result
        raw.split(";").forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val count = parts[1].toIntOrNull()
                if (count != null) result[parts[0]] = count
            }
        }
        return result
    }

    private fun serializeCounts(map: Map<String, Int>): String =
        map.entries.joinToString(";") { "${it.key}:${it.value}" }

    companion object {
        private const val PREFS_NAME = "tamil_catalogue_prefs"
        private const val KEY_TMDB_API_KEY = "tmdb_api_key"
        private const val KEY_INCLUDE_ENGLISH = "include_english"
        private const val KEY_SHOW_PERSONALIZED = "show_personalized"
        private const val KEY_DELEGATE_LINKS = "delegate_links"
        private const val KEY_PREFERRED_PROVIDERS = "preferred_providers"
        private const val KEY_LAST_ID = "last_id"
        private const val KEY_LAST_TITLE = "last_title"
        private const val KEY_LAST_TYPE = "last_type"
        private const val KEY_LAST_LANG = "last_lang"
        private const val KEY_LAST_GENRES = "last_genres"
        private const val KEY_LANG_COUNTS = "lang_counts"
        private const val KEY_GENRE_COUNTS = "genre_counts"
    }
}
