package com.ssverma.feature.tv.ui.details

import android.app.Application
import com.google.common.truth.Truth.assertThat
import com.ssverma.core.ads.manager.RewardedAdManager
import com.ssverma.core.testing.dispatcher.MainDispatcherRule
import com.ssverma.core.testing.fakes.FakeBillingRepository
import com.ssverma.core.ui.UiState
import com.ssverma.feature.tv.domain.model.SeriesRatingHeatmap
import com.ssverma.feature.tv.domain.usecase.FetchSeriesRatingHeatmapUseCase
import com.ssverma.feature.tv.domain.usecase.SeriesHeatmapParams
import com.ssverma.feature.tv.domain.usecase.TvShowDetailsUseCase
import com.ssverma.shared.ads.quota.RewardManager
import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.model.tv.TvSeason
import com.ssverma.shared.domain.model.tv.TvShow
import com.ssverma.shared.domain.repository.AppConfigRepository
import com.ssverma.shared.domain.usecase.calendar.ComputeBingeTimeLeftUseCase
import com.ssverma.shared.domain.usecase.reminder.RemoveAiringReminderUseCase
import com.ssverma.shared.domain.usecase.reminder.ScheduleAiringReminderUseCase
import com.ssverma.shared.testing.fakes.FakeReminderRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TvShowDetailsHeatmapTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val application: Application = mockk(relaxed = true)
    private val tvShowDetailsUseCase: TvShowDetailsUseCase = mockk(relaxed = true)
    private val fetchSeriesRatingHeatmapUseCase: FetchSeriesRatingHeatmapUseCase =
        mockk(relaxed = true)
    private val appConfigRepository: AppConfigRepository = mockk(relaxed = true)
    private val fakeReminderRepository = FakeReminderRepository()
    private val fakeBillingRepository = FakeBillingRepository()
    private val rewardManager: RewardManager = mockk(relaxed = true)
    private val rewardedAdManager: RewardedAdManager = mockk(relaxed = true)

    private val regularSeason = TvSeason(
        id = 10,
        title = "Season 1",
        posterImageUrl = "",
        overview = "",
        displayAirDate = null,
        seasonNumber = 1,
        episodeCount = 8,
        episodes = emptyList(),
        casts = emptyList(),
        crews = emptyList(),
        posters = emptyList(),
        videos = emptyList()
    )

    private val sampleTvShow: TvShow = mockk(relaxed = true) {
        every { id } returns 505
        every { title } returns "Sample Series"
        every { seasons } returns listOf(regularSeason)
    }

    private val sampleHeatmap = SeriesRatingHeatmap(
        seasons = emptyList(),
        maxEpisodeCount = 8,
        overallAverage = 8.4f,
        formattedOverallAverage = "8.4",
        ratedEpisodeCount = 8,
        totalEpisodeCount = 8,
        highestRatedEpisode = null,
        topSeason = null,
        totalRegularSeasons = 1,
        hasMoreSeasons = false
    )

    @Before
    fun setUp() {
        coEvery { tvShowDetailsUseCase(any()) } returns Result.Success(sampleTvShow)
        coEvery { fetchSeriesRatingHeatmapUseCase(any()) } returns Result.Success(sampleHeatmap)
        every { appConfigRepository.reminderNotificationHour } returns flowOf(9)
        every { appConfigRepository.reminderNotificationMinute } returns flowOf(0)
        every { appConfigRepository.reminderLeadDays } returns flowOf(0)
    }

    private fun createViewModel(): TvShowDetailsViewModel {
        return TvShowDetailsViewModel(
            application = application,
            tvShowId = 505,
            tvShowDetailsUseCase = tvShowDetailsUseCase,
            fetchSeriesRatingHeatmapUseCase = fetchSeriesRatingHeatmapUseCase,
            computeBingeTimeLeftUseCase = ComputeBingeTimeLeftUseCase(),
            getMediaReactionsUseCase = mockk(relaxed = true),
            toggleMediaReactionUseCase = mockk(relaxed = true),
            getDiscussionsUseCase = mockk(relaxed = true),
            postCommentUseCase = mockk(relaxed = true),
            editCommentUseCase = mockk(relaxed = true),
            reportCommentUseCase = mockk(relaxed = true),
            toggleCommentUpvoteUseCase = mockk(relaxed = true),
            deleteCommentUseCase = mockk(relaxed = true),
            getDiaryEntriesUseCase = mockk(relaxed = true),
            saveDiaryEntryUseCase = mockk(relaxed = true),
            appConfigRepository = appConfigRepository,
            affiliateRepository = mockk(relaxed = true),
            traktSyncRepository = mockk(relaxed = true),
            reminderRepository = fakeReminderRepository,
            scheduleAiringReminderUseCase = ScheduleAiringReminderUseCase(
                reminderRepository = fakeReminderRepository,
                reminderQuotaManager = rewardManager,
                appConfigRepository = appConfigRepository
            ),
            removeAiringReminderUseCase = RemoveAiringReminderUseCase(
                reminderRepository = fakeReminderRepository
            ),
            billingRepository = fakeBillingRepository,
            rewardManager = rewardManager,
            rewardedAdManager = rewardedAdManager,
            customPosterRepository = mockk(relaxed = true)
        )
    }

    @Test
    fun `opening details does not eagerly fetch heatmap`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.heatmapState.value).isEqualTo(UiState.Idle)
        coVerify(exactly = 0) { fetchSeriesRatingHeatmapUseCase(any()) }
    }

    @Test
    fun `loadSeriesHeatmapIfNeeded fetches once and ignores subsequent calls`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.loadSeriesHeatmapIfNeeded()
        advanceUntilIdle()
        viewModel.loadSeriesHeatmapIfNeeded()
        advanceUntilIdle()

        assertThat(viewModel.heatmapState.value).isInstanceOf(UiState.Success::class.java)
        coVerify(exactly = 1) {
            fetchSeriesRatingHeatmapUseCase(
                match { params ->
                    params.tvShowId == 505 &&
                            params.regularSeasonNumbers == listOf(1) &&
                            params.maxSeasonsToLoad == SeriesHeatmapParams.DEFAULT_INITIAL_SEASON_LIMIT &&
                            !params.forceRefresh
                }
            )
        }
    }

    @Test
    fun `retrySeriesHeatmap bypasses cache with forceRefresh true`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.retrySeriesHeatmap()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            fetchSeriesRatingHeatmapUseCase(
                match { params ->
                    params.tvShowId == 505 && params.forceRefresh
                }
            )
        }
    }
}
