package com.ssverma.shared.data.repository

import com.ssverma.api.service.tmdb.TmdbApiService
import com.ssverma.api.service.tmdb.convertToTmdbBackdropUrl
import com.ssverma.api.service.tmdb.convertToTmdbPosterUrl
import com.ssverma.api.service.tmdb.response.RemoteMovie
import com.ssverma.api.service.tmdb.response.RemoteTvShow
import com.ssverma.core.networking.adapter.ApiResponse
import com.ssverma.shared.data.local.db.dao.DiaryDao
import com.ssverma.shared.data.local.db.dao.WatchHistoryDao
import com.ssverma.shared.data.local.db.dao.WatchlistDao
import com.ssverma.shared.data.local.db.entity.DiaryEntryEntity
import com.ssverma.shared.data.local.db.entity.WatchHistoryEntity
import com.ssverma.shared.data.local.db.entity.WatchlistEntity
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.ImportEvent
import com.ssverma.shared.domain.model.library.ImportProgress
import com.ssverma.shared.domain.model.library.ImportReport
import com.ssverma.shared.domain.model.library.ImportTarget
import com.ssverma.shared.domain.model.library.ParsedImportFile
import com.ssverma.shared.domain.model.library.ParsedImportRow
import com.ssverma.shared.domain.notifier.WidgetSyncNotifier
import com.ssverma.shared.domain.repository.LibraryImportRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryImportRepositoryImpl @Inject constructor(
    private val tmdbApiService: TmdbApiService,
    private val watchHistoryDao: WatchHistoryDao,
    private val watchlistDao: WatchlistDao,
    private val diaryDao: DiaryDao,
    private val widgetSyncNotifier: WidgetSyncNotifier? = null
) : LibraryImportRepository {

    override fun importCsvRows(parsedFile: ParsedImportFile): Flow<ImportEvent> = flow {
        val existingHistoryIds = watchHistoryDao.getAllHistory()
            .mapTo(mutableSetOf()) { entity -> entity.mediaId }
        val existingWatchlistIds = watchlistDao.getAllWatchlist()
            .mapTo(mutableSetOf()) { entity -> entity.mediaId }
        val existingDiaryKeys = diaryDao.getAllDiaryEntriesList()
            .mapTo(mutableSetOf()) { entity ->
                DiaryDuplicateKey(
                    mediaId = entity.mediaId,
                    mediaTypeKey = entity.mediaType.lowercase(),
                    loggedAtEpochMs = entity.loggedAt
                )
            }

        val resolvedCache = mutableMapOf<LookupCacheKey, ResolvedImportMedia?>()
        val historyBatch = mutableListOf<WatchHistoryEntity>()
        val watchlistBatch = mutableListOf<WatchlistEntity>()
        val diaryBatch = mutableListOf<DiaryEntryEntity>()
        val unmatchedTitles = mutableListOf<String>()

        var matchedCount = 0
        var alreadyPresentCount = 0
        var processedCount = 0
        var importedWatchHistoryCount = 0
        var importedWatchlistCount = 0
        var importedDiaryCount = 0
        val totalCount = parsedFile.rows.size
        val fallbackTimestamp = System.currentTimeMillis()

        for (row in parsedFile.rows) {
            processedCount++
            val displayLabel = row.title.ifBlank { row.imdbId.orEmpty() }
            emit(
                ImportEvent.Progress(
                    progress = ImportProgress(
                        processedCount = processedCount - 1,
                        totalCount = totalCount,
                        matchedCount = matchedCount,
                        skippedCount = unmatchedTitles.size,
                        currentTitle = displayLabel
                    )
                )
            )

            val resolvedMedia = resolveMediaWithCache(
                row = row,
                cache = resolvedCache
            )

            if (resolvedMedia == null) {
                unmatchedTitles.add(displayLabel)
                continue
            }

            matchedCount++
            val effectiveTimestamp = row.loggedAtEpochMs ?: fallbackTimestamp
            val mediaTypeKey = resolvedMedia.mediaType.toStorageKey()

            when (row.target) {
                ImportTarget.WATCHLIST -> {
                    if (existingWatchlistIds.add(resolvedMedia.mediaId)) {
                        watchlistBatch.add(
                            WatchlistEntity(
                                mediaId = resolvedMedia.mediaId,
                                mediaType = mediaTypeKey,
                                title = resolvedMedia.title,
                                posterImageUrl = resolvedMedia.posterImageUrl,
                                backdropImageUrl = resolvedMedia.backdropImageUrl,
                                voteAvg = resolvedMedia.voteAverage,
                                releaseDate = resolvedMedia.releaseDate,
                                addedAt = effectiveTimestamp
                            )
                        )
                        importedWatchlistCount++
                    } else {
                        alreadyPresentCount++
                    }
                }

                ImportTarget.WATCH_HISTORY -> {
                    if (existingHistoryIds.add(resolvedMedia.mediaId)) {
                        historyBatch.add(
                            WatchHistoryEntity(
                                mediaId = resolvedMedia.mediaId,
                                mediaType = mediaTypeKey,
                                title = resolvedMedia.title,
                                posterImageUrl = resolvedMedia.posterImageUrl,
                                voteAvg = resolvedMedia.voteAverage,
                                watchedAt = effectiveTimestamp
                            )
                        )
                        importedWatchHistoryCount++
                    } else {
                        alreadyPresentCount++
                    }
                }

                ImportTarget.DIARY -> {
                    var wroteAnyRecord = false
                    if (existingHistoryIds.add(resolvedMedia.mediaId)) {
                        historyBatch.add(
                            WatchHistoryEntity(
                                mediaId = resolvedMedia.mediaId,
                                mediaType = mediaTypeKey,
                                title = resolvedMedia.title,
                                posterImageUrl = resolvedMedia.posterImageUrl,
                                voteAvg = resolvedMedia.voteAverage,
                                watchedAt = effectiveTimestamp
                            )
                        )
                        importedWatchHistoryCount++
                        wroteAnyRecord = true
                    }

                    val diaryKey = DiaryDuplicateKey(
                        mediaId = resolvedMedia.mediaId,
                        mediaTypeKey = mediaTypeKey,
                        loggedAtEpochMs = effectiveTimestamp
                    )
                    if (existingDiaryKeys.add(diaryKey)) {
                        diaryBatch.add(
                            DiaryEntryEntity(
                                mediaId = resolvedMedia.mediaId,
                                mediaType = mediaTypeKey,
                                title = resolvedMedia.title,
                                posterImageUrl = resolvedMedia.posterImageUrl,
                                backdropImageUrl = resolvedMedia.backdropImageUrl,
                                releaseDate = resolvedMedia.releaseDate,
                                tmdbRating = resolvedMedia.voteAverage,
                                userRating = row.userRatingOutOfFive ?: 0f,
                                review = row.review,
                                isRewatch = row.isRewatch,
                                loggedAt = effectiveTimestamp
                            )
                        )
                        importedDiaryCount++
                        wroteAnyRecord = true
                    }

                    if (!wroteAnyRecord) {
                        alreadyPresentCount++
                    }
                }
            }
        }

        if (historyBatch.isNotEmpty()) {
            watchHistoryDao.insertAll(historyBatch)
        }
        if (watchlistBatch.isNotEmpty()) {
            watchlistDao.insertAll(watchlistBatch)
        }
        if (diaryBatch.isNotEmpty()) {
            diaryDao.insertAll(diaryBatch)
        }
        if (historyBatch.isNotEmpty() || watchlistBatch.isNotEmpty()) {
            widgetSyncNotifier?.notifyWidgetDataChanged()
        }

        emit(
            ImportEvent.Completed(
                report = ImportReport(
                    source = parsedFile.source,
                    totalRows = totalCount,
                    importedWatchHistoryCount = importedWatchHistoryCount,
                    importedWatchlistCount = importedWatchlistCount,
                    importedDiaryCount = importedDiaryCount,
                    alreadyPresentCount = alreadyPresentCount,
                    unmatchedTitles = unmatchedTitles,
                    skippedRowCount = parsedFile.skippedRowCount
                )
            )
        )
    }.flowOn(Dispatchers.IO)

    private suspend fun resolveMediaWithCache(
        row: ParsedImportRow,
        cache: MutableMap<LookupCacheKey, ResolvedImportMedia?>
    ): ResolvedImportMedia? {
        val cacheKey = LookupCacheKey(
            imdbId = row.imdbId?.lowercase(),
            normalizedTitle = normalizeTitle(row.title),
            year = row.year,
            mediaTypeHint = row.mediaTypeHint
        )
        if (cache.containsKey(cacheKey)) {
            return cache[cacheKey]
        }

        val resolved = resolveMediaFromTmdb(row)
        cache[cacheKey] = resolved
        delay(TMDB_REQUEST_PACING_MILLIS)
        return resolved
    }

    private suspend fun resolveMediaFromTmdb(row: ParsedImportRow): ResolvedImportMedia? {
        val imdbId = row.imdbId
        if (!imdbId.isNullOrBlank()) {
            val found = findByImdbId(imdbId = imdbId, mediaTypeHint = row.mediaTypeHint)
            if (found != null) {
                return found
            }
        }

        if (row.title.isBlank()) {
            return null
        }

        return when (row.mediaTypeHint) {
            MediaType.Tv -> searchTvShow(title = row.title, year = row.year)
            MediaType.Movie -> searchMovie(title = row.title, year = row.year)
            else -> searchMovie(title = row.title, year = row.year)
                ?: searchTvShow(title = row.title, year = row.year)
        }
    }

    private suspend fun findByImdbId(
        imdbId: String,
        mediaTypeHint: MediaType?
    ): ResolvedImportMedia? {
        val response = tmdbApiService.findByExternalId(externalId = imdbId)
        if (response !is ApiResponse.Success) return null

        val movies = response.body.movieResults.orEmpty()
        val shows = response.body.tvResults.orEmpty()

        return if (mediaTypeHint == MediaType.Tv) {
            shows.firstOrNull()?.toResolvedMedia() ?: movies.firstOrNull()?.toResolvedMedia()
        } else {
            movies.firstOrNull()?.toResolvedMedia() ?: shows.firstOrNull()?.toResolvedMedia()
        }
    }

    private suspend fun searchMovie(title: String, year: Int?): ResolvedImportMedia? {
        val exactYearMatch = queryMovies(title = title, year = year)
        if (exactYearMatch != null) return exactYearMatch
        if (year != null) {
            return queryMovies(title = title, year = null)
        }
        return null
    }

    private suspend fun queryMovies(title: String, year: Int?): ResolvedImportMedia? {
        val response = tmdbApiService.searchMovies(query = title, year = year)
        if (response !is ApiResponse.Success) return null

        val candidates = response.body.results.orEmpty()
        if (candidates.isEmpty()) return null

        val normalizedQuery = normalizeTitle(title)
        val bestMatch = candidates.firstOrNull { candidate ->
            normalizeTitle(candidate.title.orEmpty()) == normalizedQuery &&
                    (year == null || candidate.releaseDate?.startsWith(year.toString()) == true)
        } ?: candidates.firstOrNull { candidate ->
            normalizeTitle(candidate.title.orEmpty()) == normalizedQuery
        } ?: candidates.first()

        return bestMatch.toResolvedMedia()
    }

    private suspend fun searchTvShow(title: String, year: Int?): ResolvedImportMedia? {
        val exactYearMatch = queryTvShows(title = title, year = year)
        if (exactYearMatch != null) return exactYearMatch
        if (year != null) {
            return queryTvShows(title = title, year = null)
        }
        return null
    }

    private suspend fun queryTvShows(title: String, year: Int?): ResolvedImportMedia? {
        val response = tmdbApiService.searchTvShows(query = title, firstAirDateYear = year)
        if (response !is ApiResponse.Success) return null

        val candidates = response.body.results.orEmpty()
        if (candidates.isEmpty()) return null

        val normalizedQuery = normalizeTitle(title)
        val bestMatch = candidates.firstOrNull { candidate ->
            normalizeTitle(candidate.title.orEmpty()) == normalizedQuery &&
                    (year == null || candidate.firstAirDate?.startsWith(year.toString()) == true)
        } ?: candidates.firstOrNull { candidate ->
            normalizeTitle(candidate.title.orEmpty()) == normalizedQuery
        } ?: candidates.first()

        return bestMatch.toResolvedMedia()
    }

    private fun RemoteMovie.toResolvedMedia(): ResolvedImportMedia {
        return ResolvedImportMedia(
            mediaId = id,
            mediaType = MediaType.Movie,
            title = title.orEmpty(),
            posterImageUrl = posterPath.convertToTmdbPosterUrl(),
            backdropImageUrl = backdropPath.convertToTmdbBackdropUrl(),
            voteAverage = voteAvg,
            releaseDate = releaseDate.orEmpty()
        )
    }

    private fun RemoteTvShow.toResolvedMedia(): ResolvedImportMedia {
        return ResolvedImportMedia(
            mediaId = id,
            mediaType = MediaType.Tv,
            title = title.orEmpty(),
            posterImageUrl = posterPath.convertToTmdbPosterUrl(),
            backdropImageUrl = backdropPath.convertToTmdbBackdropUrl(),
            voteAverage = voteAvg,
            releaseDate = firstAirDate.orEmpty()
        )
    }

    private fun normalizeTitle(rawTitle: String): String {
        return rawTitle.trim().lowercase().replace(NON_ALPHANUMERIC_SPACE_REGEX, " ").trim()
    }

    private fun MediaType.toStorageKey(): String = when (this) {
        MediaType.Movie -> "movie"
        MediaType.Tv -> "tv"
        MediaType.Person -> "person"
        MediaType.Unknown -> "unknown"
    }

    private data class LookupCacheKey(
        val imdbId: String?,
        val normalizedTitle: String,
        val year: Int?,
        val mediaTypeHint: MediaType?
    )

    private data class DiaryDuplicateKey(
        val mediaId: Int,
        val mediaTypeKey: String,
        val loggedAtEpochMs: Long
    )

    private data class ResolvedImportMedia(
        val mediaId: Int,
        val mediaType: MediaType,
        val title: String,
        val posterImageUrl: String,
        val backdropImageUrl: String,
        val voteAverage: Float,
        val releaseDate: String
    )

    private companion object {
        const val TMDB_REQUEST_PACING_MILLIS = 80L
        val NON_ALPHANUMERIC_SPACE_REGEX = Regex("[^a-z0-9\\s]+")
    }
}
