package com.ssverma.shared.data.repository

import com.google.common.truth.Truth.assertThat
import com.ssverma.api.service.tmdb.TmdbApiService
import com.ssverma.api.service.tmdb.response.PagedPayload
import com.ssverma.api.service.tmdb.response.RemoteFindByExternalIdResponse
import com.ssverma.api.service.tmdb.response.RemoteMovie
import com.ssverma.core.networking.adapter.ApiResponse
import com.ssverma.shared.data.local.db.dao.DiaryDao
import com.ssverma.shared.data.local.db.dao.WatchHistoryDao
import com.ssverma.shared.data.local.db.dao.WatchlistDao
import com.ssverma.shared.data.local.db.entity.WatchlistEntity
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.ImportEvent
import com.ssverma.shared.domain.model.library.ImportSource
import com.ssverma.shared.domain.model.library.ImportTarget
import com.ssverma.shared.domain.model.library.ParsedImportFile
import com.ssverma.shared.domain.model.library.ParsedImportRow
import com.ssverma.shared.domain.notifier.WidgetSyncNotifier
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class LibraryImportRepositoryImplTest {

    private val mockTmdbApiService: TmdbApiService = mockk()
    private val mockWatchHistoryDao: WatchHistoryDao = mockk(relaxed = true)
    private val mockWatchlistDao: WatchlistDao = mockk(relaxed = true)
    private val mockDiaryDao: DiaryDao = mockk(relaxed = true)
    private val mockWidgetSyncNotifier: WidgetSyncNotifier = mockk(relaxed = true)

    private lateinit var repository: LibraryImportRepositoryImpl

    @Before
    fun setUp() {
        repository = LibraryImportRepositoryImpl(
            tmdbApiService = mockTmdbApiService,
            watchHistoryDao = mockWatchHistoryDao,
            watchlistDao = mockWatchlistDao,
            diaryDao = mockDiaryDao,
            widgetSyncNotifier = mockWidgetSyncNotifier
        )
        coEvery { mockWatchHistoryDao.getAllHistory() } returns emptyList()
        coEvery { mockWatchlistDao.getAllWatchlist() } returns emptyList()
        coEvery { mockDiaryDao.getAllDiaryEntriesList() } returns emptyList()
    }

    @Test
    fun `matches imdb id caches rewatches deduplicates watchlist and pings widget once`() =
        runTest {
            val shawshank =
                mockMovie(id = 278, title = "The Shawshank Redemption", releaseDate = "1994-09-23")
            val arrival = mockMovie(id = 329865, title = "Arrival", releaseDate = "2016-11-11")

            coEvery { mockWatchlistDao.getAllWatchlist() } returns listOf(
                WatchlistEntity(
                    mediaId = 278,
                    mediaType = "movie",
                    title = "The Shawshank Redemption",
                    posterImageUrl = "",
                    backdropImageUrl = "",
                    voteAvg = 8.7f,
                    releaseDate = "1994-09-23"
                )
            )
            coEvery { mockTmdbApiService.findByExternalId("tt0111161") } returns ApiResponse.Success(
                body = RemoteFindByExternalIdResponse(
                    movieResults = listOf(shawshank),
                    tvResults = emptyList()
                ),
                payload = mockk(relaxed = true)
            )
            coEvery { mockTmdbApiService.searchMovies(query = "Arrival", year = 2016) } returns
                    ApiResponse.Success(
                        body = PagedPayload(
                            id = 0,
                            page = 1,
                            results = listOf(arrival),
                            pageCount = 1,
                            resultCount = 1
                        ),
                        payload = mockk(relaxed = true)
                    )

            val parsedFile = ParsedImportFile(
                source = ImportSource.LETTERBOXD_DIARY,
                rows = listOf(
                    ParsedImportRow(
                        title = "The Shawshank Redemption",
                        year = 1994,
                        imdbId = "tt0111161",
                        mediaTypeHint = MediaType.Movie,
                        target = ImportTarget.WATCHLIST
                    ),
                    ParsedImportRow(
                        title = "Arrival",
                        year = 2016,
                        mediaTypeHint = MediaType.Movie,
                        userRatingOutOfFive = 5.0f,
                        loggedAtEpochMs = 1_700_000_000_000L,
                        target = ImportTarget.DIARY
                    ),
                    ParsedImportRow(
                        title = "Arrival",
                        year = 2016,
                        mediaTypeHint = MediaType.Movie,
                        userRatingOutOfFive = 4.5f,
                        isRewatch = true,
                        loggedAtEpochMs = 1_710_000_000_000L,
                        target = ImportTarget.DIARY
                    )
                )
            )

            val events = repository.importCsvRows(parsedFile).toList()
            val completed = events.filterIsInstance<ImportEvent.Completed>().single()

            assertThat(completed.report.alreadyPresentCount).isEqualTo(1)
            assertThat(completed.report.importedWatchHistoryCount).isEqualTo(1)
            assertThat(completed.report.importedDiaryCount).isEqualTo(2)
            assertThat(completed.report.unmatchedTitles).isEmpty()

            coVerify(exactly = 1) { mockTmdbApiService.findByExternalId("tt0111161") }
            coVerify(exactly = 1) {
                mockTmdbApiService.searchMovies(
                    query = "Arrival",
                    year = 2016
                )
            }
            coVerify(exactly = 1) { mockWidgetSyncNotifier.notifyWidgetDataChanged() }
        }

    private fun mockMovie(
        id: Int,
        title: String,
        releaseDate: String
    ): RemoteMovie {
        return RemoteMovie(
            id = id,
            imdbId = null,
            backdropPath = "/bg.jpg",
            posterPath = "/poster.jpg",
            budget = 0L,
            title = title,
            tagline = null,
            overview = null,
            status = null,
            videoAvailable = false,
            voteAvg = 8.5f,
            voteCount = 1000,
            releaseDate = releaseDate,
            revenue = 0L,
            runtime = 120,
            popularity = 50f,
            originalLanguage = "en",
            credit = null,
            keywordPayload = null,
            imagePayload = null,
            videoPayload = null,
            genres = null,
            collection = null,
            reviews = null,
            similarMovies = null,
            recommendations = null,
            watchProviders = null,
            releaseDates = null
        )
    }
}
