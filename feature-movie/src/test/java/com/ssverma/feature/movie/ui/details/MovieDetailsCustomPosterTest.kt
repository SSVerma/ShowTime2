package com.ssverma.feature.movie.ui.details

import android.app.Activity
import android.app.Application
import com.google.common.truth.Truth.assertThat
import com.ssverma.core.ads.manager.RewardedAdManager
import com.ssverma.core.testing.dispatcher.MainDispatcherRule
import com.ssverma.core.testing.fakes.FakeBillingRepository
import com.ssverma.feature.movie.domain.usecase.MovieCollectionUseCase
import com.ssverma.feature.movie.domain.usecase.MovieDetailsUseCase
import com.ssverma.feature.movie.ui.details.component.CustomPosterGateConfig
import com.ssverma.feature.movie.ui.details.component.CustomPosterPassKey
import com.ssverma.shared.ads.gate.PassDurations
import com.ssverma.shared.ads.quota.RewardManager
import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.movie.Movie
import com.ssverma.shared.domain.repository.AppConfigRepository
import com.ssverma.shared.domain.repository.CustomPosterRepository
import com.ssverma.shared.domain.usecase.reminder.RemoveAiringReminderUseCase
import com.ssverma.shared.domain.usecase.reminder.ScheduleAiringReminderUseCase
import com.ssverma.shared.testing.fakes.FakeReminderRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MovieDetailsCustomPosterTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val application: Application = mockk(relaxed = true)
    private val movieDetailsUseCase: MovieDetailsUseCase = mockk(relaxed = true)
    private val movieCollectionUseCase: MovieCollectionUseCase = mockk(relaxed = true)
    private val appConfigRepository: AppConfigRepository = mockk(relaxed = true)
    private val fakeReminderRepository = FakeReminderRepository()
    private val fakeBillingRepository = FakeBillingRepository()
    private val rewardManager: RewardManager = mockk(relaxed = true)
    private val rewardedAdManager: RewardedAdManager = mockk(relaxed = true)
    private val customPosterRepository: CustomPosterRepository = mockk(relaxed = true)
    private val activity: Activity = mockk()

    private val sampleMovie: Movie = mockk(relaxed = true) {
        every { id } returns 550
        every { title } returns "Fight Club"
        every { movieCollection } returns null
    }

    private lateinit var viewModel: MovieDetailsViewModel

    @Before
    fun setUp() {
        coEvery { movieDetailsUseCase(any()) } returns Result.Success(sampleMovie)
        every { appConfigRepository.reminderNotificationHour } returns flowOf(9)
        every { appConfigRepository.reminderNotificationMinute } returns flowOf(0)
        every { appConfigRepository.reminderLeadDays } returns flowOf(0)
        every {
            customPosterRepository.observeCustomPosterUrl(
                550,
                MediaType.Movie
            )
        } returns flowOf(null)
        every { rewardManager.isPassActive(CustomPosterPassKey) } returns flowOf(false)

        viewModel = MovieDetailsViewModel(
            application = application,
            movieId = 550,
            movieDetailsUseCase = movieDetailsUseCase,
            movieCollectionUseCase = movieCollectionUseCase,
            getMediaReactionsUseCase = mockk(relaxed = true),
            toggleMediaReactionUseCase = mockk(relaxed = true),
            votePostCreditsUseCase = mockk(relaxed = true),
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
            customPosterRepository = customPosterRepository
        )
    }

    @Test
    fun `selectCustomPoster saves directly when feature is allowed`() = runTest {
        coEvery { rewardManager.isFeatureAllowed(CustomPosterPassKey, any(), any()) } returns true
        viewModel.openCustomPosterPicker()
        assertThat(viewModel.isCustomPosterSheetVisible.value).isTrue()

        viewModel.selectCustomPoster(
            posterUrl = "https://image.tmdb.org/t/p/w500/alt.jpg",
            movieTitle = "Fight Club"
        )
        advanceUntilIdle()

        assertThat(viewModel.isCustomPosterSheetVisible.value).isFalse()
        assertThat(viewModel.activeGateConfig.value).isNull()
        coVerify {
            customPosterRepository.setCustomPoster(
                mediaId = 550,
                mediaType = MediaType.Movie,
                posterImageUrl = "https://image.tmdb.org/t/p/w500/alt.jpg"
            )
        }
    }

    @Test
    fun `selectCustomPoster opens gate when locked and applies poster after rewarded ad`() =
        runTest {
            coEvery {
                rewardManager.isFeatureAllowed(
                    CustomPosterPassKey,
                    any(),
                    any()
                )
            } returns false
            viewModel.openCustomPosterPicker()

            viewModel.selectCustomPoster(
                posterUrl = "https://image.tmdb.org/t/p/w500/alt2.jpg",
                movieTitle = "Fight Club"
            )
            advanceUntilIdle()

            assertThat(viewModel.isCustomPosterSheetVisible.value).isFalse()
            assertThat(viewModel.activeGateConfig.value).isEqualTo(CustomPosterGateConfig)
            coVerify(exactly = 0) { customPosterRepository.setCustomPoster(any(), any(), any()) }

            val onRewardSlot = slot<() -> Unit>()
            every {
                rewardedAdManager.showRewardedAdIfReady(
                    activity = activity,
                    onAdDismissed = any(),
                    onUserEarnedReward = capture(onRewardSlot)
                )
            } answers {
                onRewardSlot.captured.invoke()
            }

            viewModel.onWatchAdForActiveGate(activity = activity, movie = sampleMovie)
            advanceUntilIdle()

            coVerify(exactly = 1) {
                rewardManager.grantTimedPass(
                    key = CustomPosterPassKey,
                    durationMs = PassDurations.DAILY_PASS_MS
                )
            }
            coVerify(exactly = 1) {
                customPosterRepository.setCustomPoster(
                    mediaId = 550,
                    mediaType = MediaType.Movie,
                    posterImageUrl = "https://image.tmdb.org/t/p/w500/alt2.jpg"
                )
            }
            assertThat(viewModel.activeGateConfig.value).isNull()
        }

    @Test
    fun `resetCustomPoster clears saved override without gate`() = runTest {
        viewModel.openCustomPosterPicker()
        viewModel.resetCustomPoster(movieTitle = "Fight Club")
        advanceUntilIdle()

        assertThat(viewModel.isCustomPosterSheetVisible.value).isFalse()
        coVerify {
            customPosterRepository.clearCustomPoster(
                mediaId = 550,
                mediaType = MediaType.Movie
            )
        }
    }
}
