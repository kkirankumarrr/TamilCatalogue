package com.kkirankumarrr.tamilcatalogue

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.LoadResponse.Companion.addActors
import com.lagradost.cloudstream3.LoadResponse.Companion.addScore
import com.lagradost.cloudstream3.LoadResponse.Companion.addTMDbId
import com.lagradost.cloudstream3.LoadResponse.Companion.addTrailer
import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.AppUtils.toJson
import com.lagradost.cloudstream3.utils.ExtractorLink
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class TamilCatalogueProvider(private val tracker: TasteTracker) : MainAPI() {
    override var mainUrl = "https://api.themoviedb.org/3"
    override var name = "Tamil Catalogue"
    override val supportedTypes = setOf(TvType.Movie, TvType.TvSeries)
    override var lang = "ta"
    override val hasMainPage = true

    private val imageBasePoster = "https://image.tmdb.org/t/p/w500"
    private val imageBaseBackdrop = "https://image.tmdb.org/t/p/w1280"

    private fun apiKey(): String = tracker.tmdbApiKey

    private fun buildUrl(path: String, params: Map<String, String> = emptyMap()): String {
        val sb = StringBuilder("$mainUrl$path?api_key=${apiKey()}&include_adult=false")
        params.forEach { (k, v) ->
            sb.append("&").append(k).append("=").append(URLEncoder.encode(v, "UTF-8"))
        }
        return sb.toString()
    }

    private suspend fun fetchPage(url: String): TmdbPageResponse? =
        runCatching {
            val text = app.get(url).text
            parseJson<TmdbPageResponse>(text)
        }.getOrNull()

    private suspend fun fetchDetail(url: String): TmdbDetailResponse? =
        runCatching {
            val text = app.get(url).text
            parseJson<TmdbDetailResponse>(text)
        }.getOrNull()

    private fun TmdbMediaItem.toSearchResponse(defaultType: String): SearchResponse {
        val resolved = resolvedType(defaultType)
        val itemUrl = "$resolved:$id"
        val poster = posterPath?.let { "$imageBasePoster$it" }
        val score = voteAverage?.takeIf { it > 0.0 }?.let { Score.from10(it) }
        val yr = releaseYear()

        return if (resolved == "tv") {
            newTvSeriesSearchResponse(displayTitle(), itemUrl, TvType.TvSeries) {
                this.posterUrl = poster
                this.year = yr
                this.score = score
            }
        } else {
            newMovieSearchResponse(displayTitle(), itemUrl, TvType.Movie) {
                this.posterUrl = poster
                this.year = yr
                this.score = score
            }
        }
    }

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

    private fun daysAgoIso(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        if (apiKey().isBlank()) {
            val hintItem = newMovieSearchResponse(
                "Setup Required: Add TMDB API Key in Extension Settings",
                "setup:0",
                TvType.Movie
            )
            return newHomePageResponse(
                listOf(HomePageList("Welcome to Tamil Catalogue", listOf(hintItem))),
                hasNext = false
            )
        }

        val rows = mutableListOf<HomePageList>()

        // 1. Dynamic personalized rows based on what the user viewed
        if (page == 1 && tracker.showPersonalized) {
            val last = tracker.getLastViewed()
            if (last != null) {
                val recUrl = buildUrl(
                    "/${last.mediaType}/${last.id}/recommendations",
                    mapOf("page" to "1")
                )
                val recItems = fetchPage(recUrl)?.results.orEmpty()
                val ranked = rankRelated(recItems, last.language, last.genreIds, last.id)
                if (ranked.isNotEmpty()) {
                    rows.add(
                        HomePageList(
                            "Because you watched ${last.title}",
                            ranked.take(20).map { it.toSearchResponse(last.mediaType) }
                        )
                    )
                }

                val topLang = tracker.getTopLanguage()
                val topGenre = tracker.getTopGenreId()
                if (topGenre != null) {
                    val tasteParams = mapOf(
                        "with_original_language" to topLang,
                        "with_genres" to topGenre.toString(),
                        "sort_by" to "popularity.desc",
                        "vote_count.gte" to "20",
                        "page" to "1",
                    )
                    val tasteItems = fetchPage(buildUrl("/discover/movie", tasteParams))
                        ?.results.orEmpty()
                        .filter { it.id != last.id }
                    if (tasteItems.isNotEmpty()) {
                        val langLabel = TmdbLookup.languageLabel(topLang)
                        val genreLabel = TmdbLookup.genreLabel(topGenre)
                        rows.add(
                            HomePageList(
                                "Picked for You ($langLabel · $genreLabel)",
                                tasteItems.take(20).map { it.toSearchResponse("movie") }
                            )
                        )
                    }
                }
            }
        }

        // 2. Curated Tamil catalogue rows
        val sectionDefs = mutableListOf(
            SectionDef(
                "Trending Tamil Movies",
                "movie",
                "/discover/movie",
                mapOf(
                    "with_original_language" to "ta",
                    "sort_by" to "popularity.desc",
                    "page" to page.toString()
                )
            ),
            SectionDef(
                "New Tamil Releases",
                "movie",
                "/discover/movie",
                mapOf(
                    "with_original_language" to "ta",
                    "primary_release_date.gte" to daysAgoIso(90),
                    "primary_release_date.lte" to todayIso(),
                    "sort_by" to "primary_release_date.desc",
                    "page" to page.toString()
                )
            ),
            SectionDef(
                "Top Rated Tamil Classics",
                "movie",
                "/discover/movie",
                mapOf(
                    "with_original_language" to "ta",
                    "sort_by" to "vote_average.desc",
                    "vote_count.gte" to "100",
                    "page" to page.toString()
                )
            ),
            SectionDef(
                "Tamil Action & Thriller",
                "movie",
                "/discover/movie",
                mapOf(
                    "with_original_language" to "ta",
                    "with_genres" to "28|53",
                    "sort_by" to "popularity.desc",
                    "vote_count.gte" to "25",
                    "page" to page.toString()
                )
            ),
            SectionDef(
                "Tamil Comedy & Drama",
                "movie",
                "/discover/movie",
                mapOf(
                    "with_original_language" to "ta",
                    "with_genres" to "35,18",
                    "sort_by" to "popularity.desc",
                    "vote_count.gte" to "25",
                    "page" to page.toString()
                )
            ),
            SectionDef(
                "Tamil Web Series",
                "tv",
                "/discover/tv",
                mapOf(
                    "with_original_language" to "ta",
                    "sort_by" to "popularity.desc",
                    "page" to page.toString()
                )
            ),
        )

        // 3. Optional English rows
        if (tracker.includeEnglish) {
            sectionDefs.add(
                SectionDef(
                    "Trending English Movies",
                    "movie",
                    "/discover/movie",
                    mapOf(
                        "with_original_language" to "en",
                        "sort_by" to "popularity.desc",
                        "vote_count.gte" to "150",
                        "page" to page.toString()
                    )
                )
            )
            sectionDefs.add(
                SectionDef(
                    "Top Rated English Movies",
                    "movie",
                    "/discover/movie",
                    mapOf(
                        "with_original_language" to "en",
                        "sort_by" to "vote_average.desc",
                        "vote_count.gte" to "2000",
                        "page" to page.toString()
                    )
                )
            )
            sectionDefs.add(
                SectionDef(
                    "Popular English Series",
                    "tv",
                    "/discover/tv",
                    mapOf(
                        "with_original_language" to "en",
                        "sort_by" to "popularity.desc",
                        "vote_count.gte" to "200",
                        "page" to page.toString()
                    )
                )
            )
        }

        for (def in sectionDefs) {
            val res = fetchPage(buildUrl(def.path, def.params))
            val items = res?.results.orEmpty()
                .filter { !it.posterPath.isNullOrBlank() }
                .map { it.toSearchResponse(def.defaultType) }
            if (items.isNotEmpty()) {
                rows.add(HomePageList(def.title, items))
            }
        }

        return newHomePageResponse(rows, hasNext = page < 5)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        if (apiKey().isBlank() || query.isBlank()) return emptyList()
        val url = buildUrl("/search/multi", mapOf("query" to query, "page" to "1"))
        val results = fetchPage(url)?.results.orEmpty()
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }

        // Prioritize Tamil first, then English, then other languages by popularity
        return results.sortedWith(
            compareBy<TmdbMediaItem> {
                when (it.originalLanguage?.lowercase()) {
                    "ta" -> 0
                    "en" -> 1
                    else -> 2
                }
            }.thenByDescending { it.popularity ?: 0.0 }
        ).map { it.toSearchResponse(it.mediaType ?: "movie") }
    }

    override suspend fun load(url: String): LoadResponse? {
        if (url.startsWith("setup:") || apiKey().isBlank()) {
            return newMovieLoadResponse("TMDB API Key Required", url, TvType.Movie, "") {
                plot = "Open CloudStream → Settings → Extensions → Tamil Catalogue → Settings (gear icon) and paste your free TMDB v3 API key from themoviedb.org/settings/api."
            }
        }

        val clean = url.substringAfterLast("/")
        val parts = clean.split(":")
        val mediaType = if (parts.size == 2) parts[0] else "movie"
        val tmdbId = (if (parts.size == 2) parts[1] else parts[0]).toIntOrNull() ?: return null

        val detailUrl = buildUrl(
            "/$mediaType/$tmdbId",
            mapOf("append_to_response" to "videos,credits,recommendations,similar")
        )
        val details = fetchDetail(detailUrl) ?: return null

        val title = details.displayTitle()
        val langCode = details.originalLanguage?.lowercase() ?: "ta"
        val genreIds = details.genres.map { it.id }

        // Record this view so the home screen adapts to the user's language and genre taste
        tracker.recordView(tmdbId, title, mediaType, langCode, genreIds)

        // Merge TMDB recommendations + similar, ranked by same language & genre overlap
        val candidateMap = LinkedHashMap<Int, TmdbMediaItem>()
        details.recommendations?.results.orEmpty().forEach { candidateMap.putIfAbsent(it.id, it) }
        details.similar?.results.orEmpty().forEach { candidateMap.putIfAbsent(it.id, it) }

        var rankedRelated = rankRelated(candidateMap.values.toList(), langCode, genreIds, tmdbId)

        // Fallback for niche/older Tamil movies with sparse TMDB recommendations
        if (rankedRelated.size < 8 && genreIds.isNotEmpty()) {
            val discoverParams = mapOf(
                "with_original_language" to langCode,
                "with_genres" to genreIds.first().toString(),
                "sort_by" to "popularity.desc",
                "page" to "1",
            )
            val fallback = fetchPage(buildUrl("/discover/$mediaType", discoverParams))
                ?.results.orEmpty()
                .filter { it.id != tmdbId && !candidateMap.containsKey(it.id) }
            rankedRelated = (rankedRelated + fallback).distinctBy { it.id }
        }

        val recResponses = rankedRelated
            .take(20)
            .map { it.toSearchResponse(mediaType) }

        val poster = details.posterPath?.let { "$imageBasePoster$it" }
        val backdrop = details.backdropPath?.let { "$imageBaseBackdrop$it" }
        val trailerUrl = details.videos?.results
            .orEmpty()
            .filter { it.site.equals("YouTube", ignoreCase = true) && !it.key.isNullOrBlank() }
            .sortedByDescending {
                (if (it.type.equals("Trailer", ignoreCase = true)) 10 else 0) +
                    (if (it.official == true) 5 else 0)
            }
            .firstOrNull()
            ?.key
            ?.let { "https://www.youtube.com/watch?v=$it" }

        val actors = details.credits?.cast
            .orEmpty()
            .take(15)
            .map { member ->
                ActorData(
                    Actor(member.name, member.profilePath?.let { "$imageBasePoster$it" }),
                    roleString = member.character
                )
            }

        val tags = buildList {
            add(TmdbLookup.languageLabel(langCode))
            addAll(details.genres.map { it.name })
        }

        val score = details.voteAverage?.takeIf { it > 0.0 }?.let { Score.from10(it) }

        val originalTitle = details.originalTitle ?: details.originalName
        val releaseYear = details.releaseYear()

        return if (mediaType == "tv") {
            val episodes = details.seasons
                .filter { it.seasonNumber > 0 && it.episodeCount > 0 }
                .flatMap { season ->
                    (1..season.episodeCount).map { epNum ->
                        val epQuery = toJson(
                            LinkQuery(
                                tmdbId = tmdbId,
                                title = title,
                                originalTitle = originalTitle,
                                year = releaseYear,
                                mediaType = "tv",
                                season = season.seasonNumber,
                                episode = epNum,
                            )
                        )
                        newEpisode(epQuery) {
                            this.name = "Episode $epNum"
                            this.season = season.seasonNumber
                            this.episode = epNum
                            this.posterUrl = season.posterPath?.let { "$imageBasePoster$it" } ?: poster
                        }
                    }
                }
            newTvSeriesLoadResponse(title, "tv:$tmdbId", TvType.TvSeries, episodes) {
                this.posterUrl = poster
                this.backgroundPosterUrl = backdrop
                this.year = releaseYear
                this.plot = details.overview
                this.tags = tags
                this.duration = details.episodeRunTime.firstOrNull()
                this.recommendations = recResponses
                this.addScore(score)
                this.addActors(actors.map { it.actor to it.roleString })
                this.addTMDbId(tmdbId.toString())
                if (trailerUrl != null) this.addTrailer(trailerUrl)
            }
        } else {
            val movieQuery = toJson(
                LinkQuery(
                    tmdbId = tmdbId,
                    title = title,
                    originalTitle = originalTitle,
                    year = releaseYear,
                    mediaType = "movie",
                )
            )
            newMovieLoadResponse(title, "movie:$tmdbId", TvType.Movie, movieQuery) {
                this.posterUrl = poster
                this.backgroundPosterUrl = backdrop
                this.year = releaseYear
                this.plot = details.overview
                this.tags = tags
                this.duration = details.runtime
                this.recommendations = recResponses
                this.addScore(score)
                this.addActors(actors.map { it.actor to it.roleString })
                this.addTMDbId(tmdbId.toString())
                if (trailerUrl != null) this.addTrailer(trailerUrl)
            }
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit,
    ): Boolean {
        if (!tracker.delegateLinks) return false

        val query = runCatching { parseJson<LinkQuery>(data) }.getOrNull() ?: return false
        if (query.title.isBlank()) return false

        val targetType = if (query.mediaType == "tv") TvType.TvSeries else TvType.Movie
        val preferredFilter = tracker.preferredProviders
            .split(",")
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()

        val providers = APIHolder.allProviders.toList().filter { provider ->
            provider !== this &&
                !provider.name.equals(this.name, ignoreCase = true) &&
                provider.supportedTypes.contains(targetType) &&
                (preferredFilter.isEmpty() || preferredFilter.contains(provider.name.lowercase(Locale.ROOT)))
        }

        if (providers.isEmpty()) return false

        val foundAny = AtomicBoolean(false)
        val wrappedCallback: (ExtractorLink) -> Unit = { link ->
            foundAny.set(true)
            callback(link)
        }

        coroutineScope {
            providers.map { provider ->
                async {
                    withTimeoutOrNull(12_000L) {
                        runCatching {
                            delegateToProvider(provider, query, isCasting, subtitleCallback, wrappedCallback)
                        }
                    }
                }
            }.awaitAll()
        }

        return foundAny.get()
    }

    private suspend fun delegateToProvider(
        provider: MainAPI,
        query: LinkQuery,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit,
    ) {
        val searchTerms = buildList {
            add(query.title)
            if (!query.originalTitle.isNullOrBlank() && !query.originalTitle.equals(query.title, ignoreCase = true)) {
                add(query.originalTitle)
            }
        }

        var bestMatch: SearchResponse? = null
        var bestScore = 0
        for (term in searchTerms) {
            val results = runCatching { provider.search(term) }.getOrNull().orEmpty()
            for (candidate in results) {
                val score = matchScore(candidate, query)
                if (score > bestScore) {
                    bestScore = score
                    bestMatch = candidate
                }
            }
            if (bestScore >= 100) break
        }

        val match = bestMatch ?: return
        if (bestScore < 60) return

        val loaded = runCatching { provider.load(match.url) }.getOrNull() ?: return
        when (loaded) {
            is MovieLoadResponse -> {
                if (query.mediaType == "movie") {
                    provider.loadLinks(loaded.dataUrl, isCasting, subtitleCallback, callback)
                }
            }
            is TvSeriesLoadResponse -> {
                if (query.mediaType == "tv") {
                    val targetSeason = query.season ?: 1
                    val targetEp = query.episode ?: 1
                    val ep = loaded.episodes.firstOrNull {
                        (it.season ?: 1) == targetSeason && it.episode == targetEp
                    } ?: return
                    provider.loadLinks(ep.data, isCasting, subtitleCallback, callback)
                }
            }
            else -> Unit
        }
    }

    private fun matchScore(candidate: SearchResponse, query: LinkQuery): Int {
        val candNorm = normalizeTitle(candidate.name)
        val targetNorm = normalizeTitle(query.title)
        val origNorm = query.originalTitle?.let { normalizeTitle(it) }

        val titleScore = when {
            candNorm.isEmpty() || targetNorm.isEmpty() -> 0
            candNorm == targetNorm || (origNorm != null && candNorm == origNorm) -> 100
            candNorm.contains(targetNorm) || targetNorm.contains(candNorm) -> 75
            origNorm != null && (candNorm.contains(origNorm) || origNorm.contains(candNorm)) -> 70
            else -> 0
        }
        if (titleScore == 0) return 0

        val yearScore = when {
            query.year == null || candidate.year == null -> 10
            candidate.year == query.year -> 30
            kotlin.math.abs(candidate.year!! - query.year) == 1 -> 15
            else -> -30
        }

        return titleScore + yearScore
    }

    private fun normalizeTitle(value: String): String =
        value.lowercase(Locale.ROOT)
            .replace(Regex("\\(\\d{4}\\)"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    private fun rankRelated(
        items: List<TmdbMediaItem>,
        preferredLang: String,
        preferredGenres: List<Int>,
        excludeId: Int,
    ): List<TmdbMediaItem> {
        val genreSet = preferredGenres.toSet()
        return items
            .filter { it.id != excludeId && !it.posterPath.isNullOrBlank() }
            .sortedByDescending { item ->
                val langScore = if (item.originalLanguage?.lowercase() == preferredLang) 100 else 0
                val genreOverlap = item.genreIds.count { it in genreSet } * 20
                val ratingBonus = ((item.voteAverage ?: 0.0) * 2).toInt()
                langScore + genreOverlap + ratingBonus
            }
    }

    private data class SectionDef(
        val title: String,
        val defaultType: String,
        val path: String,
        val params: Map<String, String>,
    )
}
