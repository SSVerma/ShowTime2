package com.ssverma.feature.person.ui.details

import com.google.common.truth.Truth.assertThat
import com.ssverma.feature.person.domain.usecase.PersonDetailsUseCase
import com.ssverma.shared.domain.Result
import com.ssverma.shared.domain.model.Gender
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.person.FilmographyCompletionBadge
import com.ssverma.shared.domain.model.person.Person
import com.ssverma.shared.domain.model.person.PersonMedia
import com.ssverma.shared.domain.usecase.person.ComputeFilmographyCompletionUseCase
import com.ssverma.shared.testing.fakes.FakeLibraryRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class PersonDetailsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val mockPersonDetailsUseCase: PersonDetailsUseCase = mockk()
    private val fakeLibraryRepository = FakeLibraryRepository()
    private val computeFilmographyCompletionUseCase = ComputeFilmographyCompletionUseCase()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `adds released remaining titles supports undo and removes queued titles`() = runTest {
        val movieOne = createPersonMedia(id = 101, releaseDate = LocalDate.of(2010, 7, 16))
        val movieTwo = createPersonMedia(id = 102, releaseDate = LocalDate.of(2014, 11, 7))
        val preExistingWatchlistMovie =
            createPersonMedia(id = 103, releaseDate = LocalDate.of(2017, 7, 21))
        val upcomingMovie = createPersonMedia(id = 104, releaseDate = LocalDate.of(2028, 7, 17))

        fakeLibraryRepository.logWatchHistory(
            mediaId = 101,
            mediaType = MediaType.Movie,
            title = "Movie 101",
            posterImageUrl = "/101.jpg",
            voteAvg = 8.8f
        )
        fakeLibraryRepository.toggleWatchlist(
            mediaId = 103,
            mediaType = MediaType.Movie,
            title = "Movie 103",
            posterImageUrl = "/103.jpg",
            backdropImageUrl = "/bg_103.jpg",
            voteAvg = 7.9f,
            releaseDate = "2017-07-21"
        )

        coEvery { mockPersonDetailsUseCase(any()) } returns Result.Success(
            createPerson(
                mediaByType = mapOf(
                    MediaType.Movie to listOf(
                        movieOne,
                        movieTwo,
                        preExistingWatchlistMovie,
                        upcomingMovie
                    )
                )
            )
        )

        val viewModel = PersonDetailsViewModel(
            personId = 525,
            personDetailsUseCase = mockPersonDetailsUseCase,
            libraryRepository = fakeLibraryRepository,
            computeFilmographyCompletionUseCase = computeFilmographyCompletionUseCase
        )

        val collectorJob = backgroundScope.launch {
            viewModel.filmographyCompletionUiState.collect {}
        }

        advanceUntilIdle()

        val initialStats = viewModel.filmographyCompletionUiState.first { state ->
            state.statsFor(MediaType.Movie) != null
        }.statsFor(MediaType.Movie)!!

        assertThat(initialStats.watchedReleasedCount).isEqualTo(1)
        assertThat(initialStats.totalReleasedCount).isEqualTo(3)
        assertThat(initialStats.upcomingCount).isEqualTo(1)
        assertThat(initialStats.inWatchlistCount).isEqualTo(1)
        assertThat(initialStats.remainingToQueueCount).isEqualTo(1)
        assertThat(initialStats.badge).isEqualTo(FilmographyCompletionBadge.RISING)

        viewModel.addRemainingToWatchlist(MediaType.Movie)
        advanceUntilIdle()

        val addedState = viewModel.filmographyCompletionUiState.first { state ->
            state.statsFor(MediaType.Movie)?.remainingToQueueCount == 0 &&
                    state.batchFeedbackEvent is BatchWatchlistFeedbackEvent.Added
        }
        val addedEvent = addedState.batchFeedbackEvent as BatchWatchlistFeedbackEvent.Added
        assertThat(addedEvent.addedMediaIds).containsExactly(102)

        viewModel.onBatchFeedbackEventConsumed(addedEvent.eventId)
        viewModel.undoBatchWatchlistAdd(
            mediaType = addedEvent.mediaType,
            mediaIds = addedEvent.addedMediaIds
        )

        val removedUndoEvent = viewModel.filmographyCompletionUiState.first { state ->
            state.batchFeedbackEvent is BatchWatchlistFeedbackEvent.Removed
        }.batchFeedbackEvent as BatchWatchlistFeedbackEvent.Removed
        assertThat(removedUndoEvent.removedCount).isEqualTo(1)

        val afterUndoWatchlist: List<SavedMediaItem> =
            fakeLibraryRepository.getAllWatchlist().first()
        assertThat(afterUndoWatchlist.map { item -> item.mediaId }).containsExactly(103)

        viewModel.onBatchFeedbackEventConsumed(removedUndoEvent.eventId)

        viewModel.removeQueuedFromWatchlist(MediaType.Movie)

        val finalWatchlist = fakeLibraryRepository.getAllWatchlist().first { list ->
            list.isEmpty()
        }
        assertThat(finalWatchlist).isEmpty()
        collectorJob.cancel()
    }

    private fun createPerson(
        mediaByType: Map<MediaType, List<PersonMedia>>
    ): Person {
        return Person(
            id = 525,
            name = "Christopher Nolan",
            biography = "Director biography",
            imageUrl = "/nolan.jpg",
            knownFor = "Directing",
            dob = "30 Jul 1970",
            gender = Gender.Male,
            placeOfBirth = "London, UK",
            imageShots = emptyList(),
            mediaByType = mediaByType,
            popularMedia = null,
            popularity = 90f,
            displayPopularity = "High"
        )
    }

    private fun createPersonMedia(
        id: Int,
        releaseDate: LocalDate
    ): PersonMedia {
        return PersonMedia(
            id = id,
            title = "Movie $id",
            posterImageUrl = "/$id.jpg",
            backdropImageUrl = "/bg_$id.jpg",
            character = "",
            overview = "Overview",
            displayReleaseDate = releaseDate.toString(),
            releaseDate = releaseDate,
            popularity = 50f,
            displayPopularity = "High",
            voteAverage = 8.5f,
            voteCount = 1000,
            genres = emptyList(),
            creditId = "credit_$id",
            department = "Directing",
            job = "Director",
            mediaType = MediaType.Movie
        )
    }
}
