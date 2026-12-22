package com.ssverma.shared.domain.usecase.calendar

import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarSource
import com.ssverma.shared.domain.model.calendar.TvScheduleHint
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.reminder.AiringReminder
import com.ssverma.shared.domain.model.reminder.ReminderType
import com.ssverma.shared.domain.model.trakt.TraktUpNextEpisode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BuildReleaseCalendarUseCaseTest {

    private val useCase = BuildReleaseCalendarUseCase(ComputeBingeTimeLeftUseCase())
    private val today = LocalDate.of(2026, 12, 22)

    @Test
    fun `deduplicates movie reminder over watchlist entry and keeps reminder badge`() {
        val movieDate = today.plusDays(10)
        val reminder = AiringReminder(
            mediaId = 101,
            mediaType = MediaType.Movie,
            reminderType = ReminderType.MOVIE_RELEASE,
            mediaTitle = "Dune: Part Three",
            posterImageUrl = "/dune.jpg",
            airDate = movieDate.toString(),
            reminderTimeMillis = 1000L
        )
        val watchlistMovie = SavedMediaItem(
            mediaId = 101,
            mediaType = MediaType.Movie,
            title = "Dune: Part Three",
            posterImageUrl = "/dune.jpg",
            backdropImageUrl = "",
            voteAvg = 8.7f,
            releaseDate = movieDate.toString(),
            addedAt = 0L
        )

        val summary = useCase(
            BuildReleaseCalendarParams(
                watchlistItems = listOf(watchlistMovie),
                reminders = listOf(reminder),
                inProgressShows = emptyList(),
                referenceDate = today
            )
        )

        assertEquals(1, summary.movieReleasesCount)
        assertEquals(1, summary.totalUpcomingItems)
        val dayItems = summary.itemsByDate[movieDate].orEmpty()
        assertEquals(1, dayItems.size)
        assertEquals(ReleaseCalendarSource.REMINDER, dayItems.first().source)
        assertTrue(dayItems.first().hasReminder)
    }

    @Test
    fun `includes live TMDB TV schedule hints and computes binge time remaining`() {
        val nextAirDate = today.plusDays(4)
        val progress = TraktUpNextEpisode(
            showTmdbId = 95396,
            showTitle = "Severance",
            showPosterPath = "/severance.jpg",
            seasonNumber = 2,
            episodeNumber = 7,
            episodeTitle = "Chikhai Bardo",
            totalAired = 10,
            totalCompleted = 6
        )
        val scheduleHint = TvScheduleHint(
            showId = 95396,
            title = "Severance",
            posterImageUrl = "/severance.jpg",
            nextEpisodeAirDate = nextAirDate,
            nextSeasonNumber = 2,
            nextEpisodeNumber = 7,
            nextEpisodeTitle = "Chikhai Bardo",
            averageRuntimeMinutes = 50,
            totalAiredEpisodes = 10
        )

        val summary = useCase(
            BuildReleaseCalendarParams(
                watchlistItems = emptyList(),
                reminders = emptyList(),
                inProgressShows = listOf(progress),
                tvScheduleHints = mapOf(95396 to scheduleHint),
                referenceDate = today
            )
        )

        assertEquals(1, summary.tvEpisodesCount)
        assertEquals(1, summary.showsInProgressCount)
        assertEquals(200, summary.totalBingeMinutesRemaining)
        val dayItems = summary.itemsByDate[nextAirDate].orEmpty()
        assertEquals(1, dayItems.size)
        assertEquals(4, dayItems.first().remainingEpisodes)
        assertEquals(50, dayItems.first().averageRuntimeMinutes)
    }

    @Test
    fun `excludes items outside the display window`() {
        val tooOld = today.minusDays(90)
        val tooFar = today.plusDays(240)
        val watchlist = listOf(
            SavedMediaItem(
                mediaId = 1,
                mediaType = MediaType.Movie,
                title = "Old Release",
                posterImageUrl = "",
                backdropImageUrl = "",
                voteAvg = 7.0f,
                releaseDate = tooOld.toString(),
                addedAt = 0L
            ),
            SavedMediaItem(
                mediaId = 2,
                mediaType = MediaType.Movie,
                title = "Far Release",
                posterImageUrl = "",
                backdropImageUrl = "",
                voteAvg = 7.0f,
                releaseDate = tooFar.toString(),
                addedAt = 0L
            )
        )

        val summary = useCase(
            BuildReleaseCalendarParams(
                watchlistItems = watchlist,
                reminders = emptyList(),
                inProgressShows = emptyList(),
                referenceDate = today
            )
        )

        assertTrue(summary.itemsByDate.isEmpty())
        assertEquals(0, summary.totalUpcomingItems)
    }
}
