package com.ssverma.shared.domain.model.calendar

import com.ssverma.shared.domain.model.MediaType
import java.time.LocalDate

enum class ReleaseCalendarItemType {
    MOVIE_RELEASE,
    TV_EPISODE
}

enum class ReleaseCalendarSource {
    REMINDER,
    WATCHLIST,
    LIVE_TMDB
}

/**
 * Represents a single scheduled movie release or TV episode airing displayed on the calendar.
 */
data class ReleaseCalendarItem(
    val mediaId: Int,
    val mediaType: MediaType,
    val itemType: ReleaseCalendarItemType,
    val source: ReleaseCalendarSource,
    val title: String,
    val posterImageUrl: String,
    val airDate: LocalDate,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val hasReminder: Boolean = false,
    val remainingEpisodes: Int? = null,
    val averageRuntimeMinutes: Int? = null,
    val isRuntimeEstimated: Boolean = false
)

/**
 * Precomputed remaining watch duration estimate for a TV series.
 */
data class BingeTimeEstimate(
    val totalEpisodes: Int,
    val watchedEpisodes: Int,
    val remainingEpisodes: Int,
    val averageRuntimeMinutes: Int,
    val remainingMinutes: Int,
    val totalMinutes: Int,
    val isEstimated: Boolean
) {
    val hasRemaining: Boolean
        get() = remainingEpisodes > 0

    val progressFraction: Float
        get() = if (totalEpisodes > 0) {
            (watchedEpisodes.toFloat() / totalEpisodes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/**
 * Lightweight enriched TV schedule snapshot fetched from TMDB or cache.
 */
data class TvScheduleHint(
    val showId: Int,
    val title: String,
    val posterImageUrl: String,
    val nextEpisodeAirDate: LocalDate? = null,
    val nextSeasonNumber: Int? = null,
    val nextEpisodeNumber: Int? = null,
    val nextEpisodeTitle: String? = null,
    val averageRuntimeMinutes: Int? = null,
    val totalAiredEpisodes: Int? = null
)

/**
 * Remaining binge duration breakdown for a single in-progress TV show.
 */
data class ShowBingeSummary(
    val showId: Int,
    val title: String,
    val posterImageUrl: String,
    val watchedEpisodes: Int,
    val totalEpisodes: Int,
    val remainingEpisodes: Int,
    val averageRuntimeMinutes: Int,
    val remainingMinutes: Int,
    val isEstimated: Boolean
)

/**
 * Aggregate state powering the visual release calendar screen.
 */
data class ReleaseCalendarSummary(
    val itemsByDate: Map<LocalDate, List<ReleaseCalendarItem>>,
    val bingeSummaries: List<ShowBingeSummary>,
    val totalUpcomingItems: Int,
    val movieReleasesCount: Int,
    val tvEpisodesCount: Int,
    val totalBingeMinutesRemaining: Int,
    val showsInProgressCount: Int
)
