package com.kkirankumarrr.tamilcatalogue

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty

@JsonIgnoreProperties(ignoreUnknown = true)
data class LinkQuery(
    @JsonProperty("tmdbId") val tmdbId: Int = 0,
    @JsonProperty("title") val title: String = "",
    @JsonProperty("originalTitle") val originalTitle: String? = null,
    @JsonProperty("year") val year: Int? = null,
    @JsonProperty("mediaType") val mediaType: String = "movie",
    @JsonProperty("season") val season: Int? = null,
    @JsonProperty("episode") val episode: Int? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class TmdbPageResponse(
    @JsonProperty("page") val page: Int = 1,
    @JsonProperty("results") val results: List<TmdbMediaItem> = emptyList(),
    @JsonProperty("total_pages") val totalPages: Int = 1,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class TmdbMediaItem(
    @JsonProperty("id") val id: Int = 0,
    @JsonProperty("media_type") val mediaType: String? = null,
    @JsonProperty("title") val title: String? = null,
    @JsonProperty("name") val name: String? = null,
    @JsonProperty("original_title") val originalTitle: String? = null,
    @JsonProperty("original_name") val originalName: String? = null,
    @JsonProperty("original_language") val originalLanguage: String? = null,
    @JsonProperty("poster_path") val posterPath: String? = null,
    @JsonProperty("backdrop_path") val backdropPath: String? = null,
    @JsonProperty("release_date") val releaseDate: String? = null,
    @JsonProperty("first_air_date") val firstAirDate: String? = null,
    @JsonProperty("vote_average") val voteAverage: Double? = null,
    @JsonProperty("popularity") val popularity: Double? = null,
    @JsonProperty("genre_ids") val genreIds: List<Int> = emptyList(),
) {
    fun displayTitle(): String = title ?: name ?: originalTitle ?: originalName ?: "Untitled"
    fun releaseYear(): Int? = (releaseDate ?: firstAirDate)?.take(4)?.toIntOrNull()
    fun resolvedType(defaultType: String): String = when (mediaType) {
        "movie", "tv" -> mediaType
        else -> if (title != null || releaseDate != null) "movie" else if (name != null || firstAirDate != null) "tv" else defaultType
    }
}

@JsonIgnoreProperties(ignoreUnknown = true)
data class TmdbDetailResponse(
    @JsonProperty("id") val id: Int = 0,
    @JsonProperty("title") val title: String? = null,
    @JsonProperty("name") val name: String? = null,
    @JsonProperty("original_title") val originalTitle: String? = null,
    @JsonProperty("original_name") val originalName: String? = null,
    @JsonProperty("original_language") val originalLanguage: String? = null,
    @JsonProperty("overview") val overview: String? = null,
    @JsonProperty("poster_path") val posterPath: String? = null,
    @JsonProperty("backdrop_path") val backdropPath: String? = null,
    @JsonProperty("release_date") val releaseDate: String? = null,
    @JsonProperty("first_air_date") val firstAirDate: String? = null,
    @JsonProperty("runtime") val runtime: Int? = null,
    @JsonProperty("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    @JsonProperty("vote_average") val voteAverage: Double? = null,
    @JsonProperty("genres") val genres: List<TmdbGenre> = emptyList(),
    @JsonProperty("credits") val credits: TmdbCredits? = null,
    @JsonProperty("videos") val videos: TmdbVideoList? = null,
    @JsonProperty("recommendations") val recommendations: TmdbPageResponse? = null,
    @JsonProperty("similar") val similar: TmdbPageResponse? = null,
    @JsonProperty("seasons") val seasons: List<TmdbSeason> = emptyList(),
) {
    fun displayTitle(): String = title ?: name ?: originalTitle ?: originalName ?: "Untitled"
    fun releaseYear(): Int? = (releaseDate ?: firstAirDate)?.take(4)?.toIntOrNull()
}

@JsonIgnoreProperties(ignoreUnknown = true)
data class TmdbGenre(
    @JsonProperty("id") val id: Int = 0,
    @JsonProperty("name") val name: String = "",
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class TmdbCredits(
    @JsonProperty("cast") val cast: List<TmdbCastMember> = emptyList(),
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class TmdbCastMember(
    @JsonProperty("name") val name: String = "",
    @JsonProperty("character") val character: String? = null,
    @JsonProperty("profile_path") val profilePath: String? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class TmdbVideoList(
    @JsonProperty("results") val results: List<TmdbVideo> = emptyList(),
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class TmdbVideo(
    @JsonProperty("key") val key: String? = null,
    @JsonProperty("site") val site: String? = null,
    @JsonProperty("type") val type: String? = null,
    @JsonProperty("official") val official: Boolean? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class TmdbSeason(
    @JsonProperty("season_number") val seasonNumber: Int = 0,
    @JsonProperty("episode_count") val episodeCount: Int = 0,
    @JsonProperty("name") val name: String? = null,
    @JsonProperty("poster_path") val posterPath: String? = null,
)

object TmdbLookup {
    val languageNames = mapOf(
        "ta" to "Tamil",
        "en" to "English",
        "ml" to "Malayalam",
        "te" to "Telugu",
        "hi" to "Hindi",
        "kn" to "Kannada",
        "ko" to "Korean",
        "ja" to "Japanese",
        "fr" to "French",
        "es" to "Spanish",
    )

    val movieGenreNames = mapOf(
        28 to "Action",
        12 to "Adventure",
        16 to "Animation",
        35 to "Comedy",
        80 to "Crime",
        99 to "Documentary",
        18 to "Drama",
        10751 to "Family",
        14 to "Fantasy",
        36 to "History",
        27 to "Horror",
        10402 to "Music",
        9648 to "Mystery",
        10749 to "Romance",
        878 to "Sci-Fi",
        53 to "Thriller",
        10752 to "War",
    )

    val tvGenreNames = mapOf(
        10759 to "Action & Adventure",
        16 to "Animation",
        35 to "Comedy",
        80 to "Crime",
        99 to "Documentary",
        18 to "Drama",
        10751 to "Family",
        9648 to "Mystery",
        10765 to "Sci-Fi & Fantasy",
    )

    fun languageLabel(code: String?): String =
        languageNames[code?.lowercase()] ?: code?.uppercase() ?: "Tamil"

    fun genreLabel(id: Int, isTv: Boolean = false): String =
        (if (isTv) tvGenreNames[id] else movieGenreNames[id])
            ?: movieGenreNames[id]
            ?: tvGenreNames[id]
            ?: "Popular"
}
