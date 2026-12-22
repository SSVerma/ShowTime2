package com.ssverma.feature.library.ui.calendar

import com.ssverma.api.service.tmdb.TmdbApiService
import com.ssverma.api.service.tmdb.response.RemoteTvEpisode
import com.ssverma.api.service.tmdb.response.RemoteTvShow
import com.ssverma.core.networking.adapter.ApiResponse
import com.ssverma.core.testing.dispatcher.MainDispatcherRule
import com.ssverma.feature.library.ui.calendar.cache.TvScheduleHintCache
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.calendar.TvScheduleHint
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.reminder.AiringReminder
import com.ssverma.shared.domain.model.trakt.TraktUpNextEpisode
import com.ssverma.shared.domain.repository.LibraryRepository
import com.ssverma.shared.domain.repository.ReminderRepository
import com.ssverma.shared.domain.repository.TraktSyncRepository
import com.ssverma.shared.domain.usecase.calendar.BuildReleaseCalendarUseCase
import com.ssverma.shared.domain.usecase.calendar.ComputeBingeTimeLeftUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class ReleaseCalendarViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val watchlistFlow = MutableStateFlow<List<SavedMediaItem>>(emptyList())
    private val remindersFlow = MutableStateFlow<List<AiringReminder>>(emptyList())
    private val upNextFlow = MutableStateFlow<List<TraktUpNextEpisode>>(emptyList())

    private val libraryRepository: LibraryRepository = mockk(relaxed = true)
    private val reminderRepository: ReminderRepository = mockk(relaxed = true)
    private val traktSyncRepository: TraktSyncRepository = mockk(relaxed = true)
    private val tmdbApiService: TmdbApiService = mockk(relaxed = true)
    private val buildReleaseCalendarUseCase =
        BuildReleaseCalendarUseCase(ComputeBingeTimeLeftUseCase())

    @Before
    fun setUp() {
        every { libraryRepository.getAllWatchlist() } returns watchlistFlow
        every { reminderRepository.getActiveReminders() } returns remindersFlow
        every { traktSyncRepository.getUpNextQueueFlow() } returns upNextFlow
    }

    private fun fakeRemoteShow(showId: Int, nextAirDate: String? = null): RemoteTvShow {
        val nextEpisode = nextAirDate?.let { date ->
            RemoteTvEpisode(
                id = showId * 100 + 1,
                title = "Next Ep",
                posterPath = null,
                overview = null,
                airDate = date,
                episodeNumber = 3,
                seasonNumber = 1,
                voteAvg = 8.0f,
                voteCount = 10,
                credit = null,
                guestStars = null,
                imagePayload = null,
                videoPayload = null,
                runtime = 42
            )
        }
        return RemoteTvShow(
            id = showId,
            backdropPath = null,
            posterPath = "/poster_$showId.jpg",
            title = "Show $showId",
            tagline = null,
            overview = null,
            status = "Returning Series",
            voteAvg = 8.0f,
            voteCount = 100,
            firstAirDate = "2026-01-01",
            popularity = 10f,
            originalLanguage = "en",
            seasonCount = 1,
            episodeCount = 10,
            credit = null,
            keywordPayload = null,
            imagePayload = null,
            videoPayload = null,
            genres = null,
            reviews = null,
            similarTvShows = null,
            recommendations = null,
            seasons = null,
            watchProviders = null,
            nextEpisodeToAir = nextEpisode,
            lastEpisodeToAir = null,
            episodeRunTime = listOf(42)
        )
    }

    @Test
    fun `reopening screen with warm singleton cache makes zero TMDB calls`() = runTest {
        val cache = TvScheduleHintCache()
        val futureDate = LocalDate.now().plusDays(3)
        cache.put(
            TvScheduleHint(
                showId = 777,
                title = "Cached Show",
                posterImageUrl = "",
                nextEpisodeAirDate = futureDate,
                nextSeasonNumber = 1,
                nextEpisodeNumber = 2,
                averageRuntimeMinutes = 50,
                totalAiredEpisodes = 8
            )
        )
        upNextFlow.value = listOf(
            TraktUpNextEpisode(
                showTmdbId = 777,
                showTitle = "Cached Show",
                seasonNumber = 1,
                episodeNumber = 2,
                episodeTitle = "Ep 2",
                totalAired = 8,
                totalCompleted = 4
            )
        )

        val viewModel = ReleaseCalendarViewModel(
            libraryRepository = libraryRepository,
            reminderRepository = reminderRepository,
            traktSyncRepository = traktSyncRepository,
            tmdbApiService = tmdbApiService,
            buildReleaseCalendarUseCase = buildReleaseCalendarUseCase,
            scheduleHintCache = cache
        )

        val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        advanceUntilIdle()

        coVerify(exactly = 0) { tmdbApiService.getTvShowDetails(any(), any()) }
        val state = viewModel.uiState.first { it.tvEpisodesCount == 1 }
        assertEquals(200, state.totalBingeMinutesRemaining)
        collectorJob.cancel()
    }

    @Test
    fun `enriches at most 10 unique TV shows and skips second fetch until forceRefresh`() =
        runTest {
            val cache = TvScheduleHintCache()
            watchlistFlow.value = (1..15).map { showId ->
                SavedMediaItem(
                    mediaId = showId,
                    mediaType = MediaType.Tv,
                    title = "Show $showId",
                    posterImageUrl = "",
                    backdropImageUrl = "",
                    voteAvg = 7.5f,
                    releaseDate = "",
                    addedAt = showId.toLong()
                )
            }
            coEvery { tmdbApiService.getTvShowDetails(any(), any()) } answers {
                val showId = firstArg<Int>()
                ApiResponse.Success(
                    body = fakeRemoteShow(showId = showId),
                    payload = mockk(relaxed = true)
                )
            }

            val viewModel = ReleaseCalendarViewModel(
                libraryRepository = libraryRepository,
                reminderRepository = reminderRepository,
                traktSyncRepository = traktSyncRepository,
                tmdbApiService = tmdbApiService,
                buildReleaseCalendarUseCase = buildReleaseCalendarUseCase,
                scheduleHintCache = cache
            )

            coVerify(timeout = 3_000, exactly = 10) {
                tmdbApiService.getTvShowDetails(
                    any(),
                    any()
                )
            }

            // Force refresh bypasses cache and re-fetches capped 10 shows
            viewModel.refreshSchedule()

            coVerify(timeout = 3_000, exactly = 20) {
                tmdbApiService.getTvShowDetails(
                    any(),
                    any()
                )
            }
        }

    @Test
    fun `controls update view mode, filter, period navigation, and jumpToToday`() = runTest {
        val viewModel = ReleaseCalendarViewModel(
            libraryRepository = libraryRepository,
            reminderRepository = reminderRepository,
            traktSyncRepository = traktSyncRepository,
            tmdbApiService = tmdbApiService,
            buildReleaseCalendarUseCase = buildReleaseCalendarUseCase,
            scheduleHintCache = TvScheduleHintCache()
        )
        val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        val initialMonth = YearMonth.now()
        viewModel.setMediaFilter(CalendarMediaFilter.MOVIE)
        viewModel.moveNextPeriod()

        val monthState = viewModel.uiState.first {
            it.mediaFilter == CalendarMediaFilter.MOVIE &&
                    it.visibleMonth == initialMonth.plusMonths(1)
        }
        assertEquals(CalendarMediaFilter.MOVIE, monthState.mediaFilter)
        assertEquals(initialMonth.plusMonths(1), monthState.visibleMonth)

        viewModel.movePreviousPeriod()
        viewModel.setViewMode(CalendarViewMode.WEEK)
        viewModel.moveNextPeriod()

        val weekState = viewModel.uiState.first {
            it.viewMode == CalendarViewMode.WEEK &&
                    it.selectedDate == LocalDate.now().plusWeeks(1)
        }
        assertEquals(CalendarViewMode.WEEK, weekState.viewMode)
        assertEquals(LocalDate.now().plusWeeks(1), weekState.selectedDate)

        viewModel.jumpToToday()

        val todayState = viewModel.uiState.first { it.selectedDate == LocalDate.now() }
        assertEquals(LocalDate.now(), todayState.selectedDate)
        collectorJob.cancel()
    }
}
