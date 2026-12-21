package com.ssverma.shared.domain.usecase.person

import com.google.common.truth.Truth.assertThat
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.person.FilmographyCompletionBadge
import com.ssverma.shared.domain.model.person.PersonMedia
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class ComputeFilmographyCompletionUseCaseTest {

    private lateinit var useCase: ComputeFilmographyCompletionUseCase

    private val referenceDate = LocalDate.of(2026, 12, 21)

    @Before
    fun setUp() {
        useCase = ComputeFilmographyCompletionUseCase()
    }

    @Test
    fun `empty media map returns empty summary`() {
        val summary = useCase(
            mediaByType = emptyMap(),
            watchedItems = emptyList(),
            watchlistItems = emptyList(),
            referenceDate = referenceDate
        )

        assertThat(summary.statsByMediaType).isEmpty()
        assertThat(summary.watchedKeys).isEmpty()
        assertThat(summary.watchlistKeys).isEmpty()
    }

    @Test
    fun `computes released counts upcoming credits and remaining watchlist items accurately`() {
        val releasedWatched = createPersonMedia(
            id = 1,
            mediaType = MediaType.Movie,
            releaseDate = LocalDate.of(2010, 7, 16)
        )
        val releasedQueued = createPersonMedia(
            id = 2,
            mediaType = MediaType.Movie,
            releaseDate = LocalDate.of(2014, 11, 7)
        )
        val releasedRemaining = createPersonMedia(
            id = 3,
            mediaType = MediaType.Movie,
            releaseDate = LocalDate.of(2020, 8, 26)
        )
        val duplicateReleasedRemaining = createPersonMedia(
            id = 3,
            mediaType = MediaType.Movie,
            releaseDate = LocalDate.of(2020, 8, 26)
        )
        val releasedRemainingTwo = createPersonMedia(
            id = 4,
            mediaType = MediaType.Movie,
            releaseDate = LocalDate.of(2023, 7, 21)
        )
        val futureUpcoming = createPersonMedia(
            id = 5,
            mediaType = MediaType.Movie,
            releaseDate = LocalDate.of(2027, 7, 17)
        )
        val tbaUpcoming = createPersonMedia(
            id = 6,
            mediaType = MediaType.Movie,
            releaseDate = null
        )

        val summary = useCase(
            mediaByType = mapOf(
                MediaType.Movie to listOf(
                    releasedWatched,
                    releasedQueued,
                    releasedRemaining,
                    duplicateReleasedRemaining,
                    releasedRemainingTwo,
                    futureUpcoming,
                    tbaUpcoming
                )
            ),
            watchedItems = listOf(createSavedItem(id = 1, mediaType = MediaType.Movie)),
            watchlistItems = listOf(createSavedItem(id = 2, mediaType = MediaType.Movie)),
            referenceDate = referenceDate
        )

        val stats = summary.statsFor(MediaType.Movie)!!
        assertThat(stats.totalReleasedCount).isEqualTo(4)
        assertThat(stats.watchedReleasedCount).isEqualTo(1)
        assertThat(stats.upcomingCount).isEqualTo(2)
        assertThat(stats.inWatchlistCount).isEqualTo(1)
        assertThat(stats.progressPercent).isEqualTo(25)
        assertThat(stats.badge).isEqualTo(FilmographyCompletionBadge.RISING)
        assertThat(stats.isComplete).isFalse()
        assertThat(stats.remainingToQueueItems.map { item -> item.id }).containsExactly(3, 4)
        assertThat(stats.queuedMediaIds).containsExactly(2)
        assertThat(summary.isWatched(releasedWatched)).isTrue()
        assertThat(summary.isInWatchlist(releasedQueued)).isTrue()
        assertThat(summary.isWatched(releasedRemaining)).isFalse()
    }

    @Test
    fun `awards completionist badge only when every released credit is watched`() {
        val movieOne = createPersonMedia(
            id = 10,
            mediaType = MediaType.Movie,
            releaseDate = LocalDate.of(2005, 6, 15)
        )
        val movieTwo = createPersonMedia(
            id = 11,
            mediaType = MediaType.Movie,
            releaseDate = LocalDate.of(2008, 7, 18)
        )
        val unreleased = createPersonMedia(
            id = 12,
            mediaType = MediaType.Movie,
            releaseDate = LocalDate.of(2028, 1, 1)
        )

        val summary = useCase(
            mediaByType = mapOf(MediaType.Movie to listOf(movieOne, movieTwo, unreleased)),
            watchedItems = listOf(
                createSavedItem(id = 10, mediaType = MediaType.Movie),
                createSavedItem(id = 11, mediaType = MediaType.Movie)
            ),
            watchlistItems = emptyList(),
            referenceDate = referenceDate
        )

        val stats = summary.statsFor(MediaType.Movie)!!
        assertThat(stats.isComplete).isTrue()
        assertThat(stats.progressPercent).isEqualTo(100)
        assertThat(stats.badge).isEqualTo(FilmographyCompletionBadge.COMPLETIONIST)
        assertThat(stats.remainingToQueueItems).isEmpty()
    }

    @Test
    fun `assigns fan and superfan badges at expected thresholds`() {
        val movies = (1..4).map { id ->
            createPersonMedia(
                id = id,
                mediaType = MediaType.Movie,
                releaseDate = LocalDate.of(2000 + id, 1, 1)
            )
        }

        val fanSummary = useCase(
            mediaByType = mapOf(MediaType.Movie to movies),
            watchedItems = listOf(
                createSavedItem(id = 1, mediaType = MediaType.Movie),
                createSavedItem(id = 2, mediaType = MediaType.Movie)
            ),
            watchlistItems = emptyList(),
            referenceDate = referenceDate
        )
        assertThat(fanSummary.statsFor(MediaType.Movie)?.badge)
            .isEqualTo(FilmographyCompletionBadge.FAN)

        val superfanSummary = useCase(
            mediaByType = mapOf(MediaType.Movie to movies),
            watchedItems = listOf(
                createSavedItem(id = 1, mediaType = MediaType.Movie),
                createSavedItem(id = 2, mediaType = MediaType.Movie),
                createSavedItem(id = 3, mediaType = MediaType.Movie)
            ),
            watchlistItems = emptyList(),
            referenceDate = referenceDate
        )
        assertThat(superfanSummary.statsFor(MediaType.Movie)?.badge)
            .isEqualTo(FilmographyCompletionBadge.SUPERFAN)
    }

    @Test
    fun `does not collide movie and tv watched status when ids match`() {
        val movie = createPersonMedia(
            id = 50,
            mediaType = MediaType.Movie,
            releaseDate = LocalDate.of(2019, 5, 1)
        )
        val tvShow = createPersonMedia(
            id = 50,
            mediaType = MediaType.Tv,
            releaseDate = LocalDate.of(2020, 5, 1)
        )

        val summary = useCase(
            mediaByType = mapOf(
                MediaType.Movie to listOf(movie),
                MediaType.Tv to listOf(tvShow)
            ),
            watchedItems = listOf(createSavedItem(id = 50, mediaType = MediaType.Movie)),
            watchlistItems = emptyList(),
            referenceDate = referenceDate
        )

        assertThat(summary.statsFor(MediaType.Movie)?.watchedReleasedCount).isEqualTo(1)
        assertThat(summary.statsFor(MediaType.Tv)?.watchedReleasedCount).isEqualTo(0)
        assertThat(summary.isWatched(movie)).isTrue()
        assertThat(summary.isWatched(tvShow)).isFalse()
    }

    @Test
    fun `excludes items whose mediaId already exists in watchlist with another type`() {
        val tvShow = createPersonMedia(
            id = 77,
            mediaType = MediaType.Tv,
            releaseDate = LocalDate.of(2022, 3, 1)
        )

        val summary = useCase(
            mediaByType = mapOf(MediaType.Tv to listOf(tvShow)),
            watchedItems = emptyList(),
            watchlistItems = listOf(createSavedItem(id = 77, mediaType = MediaType.Movie)),
            referenceDate = referenceDate
        )

        assertThat(summary.statsFor(MediaType.Tv)?.remainingToQueueCount).isEqualTo(0)
    }

    private fun createPersonMedia(
        id: Int,
        mediaType: MediaType,
        releaseDate: LocalDate?
    ): PersonMedia {
        return PersonMedia(
            id = id,
            title = "Title $id",
            posterImageUrl = "/poster_$id.jpg",
            backdropImageUrl = "/backdrop_$id.jpg",
            character = "Role",
            overview = "Overview",
            displayReleaseDate = releaseDate?.toString(),
            releaseDate = releaseDate,
            popularity = 10f,
            displayPopularity = "High",
            voteAverage = 8.0f,
            voteCount = 100,
            genres = emptyList(),
            creditId = "credit_$id",
            department = "Directing",
            job = "Director",
            mediaType = mediaType
        )
    }

    private fun createSavedItem(
        id: Int,
        mediaType: MediaType
    ): SavedMediaItem {
        return SavedMediaItem(
            mediaId = id,
            mediaType = mediaType,
            title = "Saved $id",
            posterImageUrl = "/poster_$id.jpg",
            backdropImageUrl = "/backdrop_$id.jpg",
            voteAvg = 8.0f,
            releaseDate = "2020-01-01",
            addedAt = 100L
        )
    }
}
