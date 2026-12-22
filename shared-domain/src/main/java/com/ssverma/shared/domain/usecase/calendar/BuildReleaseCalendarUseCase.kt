package com.ssverma.shared.domain.usecase.calendar

import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarItem
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarItemType
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarSource
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarSummary
import com.ssverma.shared.domain.model.calendar.ShowBingeSummary
import com.ssverma.shared.domain.model.calendar.TvScheduleHint
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.reminder.AiringReminder
import com.ssverma.shared.domain.model.reminder.ReminderType
import com.ssverma.shared.domain.model.trakt.TraktUpNextEpisode
import com.ssverma.shared.domain.utils.DateUtils
import java.time.LocalDate
import java.util.TreeMap
import javax.inject.Inject

data class BuildReleaseCalendarParams(
    val watchlistItems: List<SavedMediaItem>,
    val reminders: List<AiringReminder>,
    val inProgressShows: List<TraktUpNextEpisode>,
    val tvScheduleHints: Map<Int, TvScheduleHint> = emptyMap(),
    val referenceDate: LocalDate = LocalDate.now()
)

private data class CalendarMediaKey(
    val mediaId: Int,
    val mediaType: MediaType
)

/**
 * Merges local reminders, watchlist movie release dates, in-progress TV shows,
 * and optional bounded TMDB schedule hints into a unified visual calendar model.
 */
class BuildReleaseCalendarUseCase @Inject constructor(
    private val computeBingeTimeLeftUseCase: ComputeBingeTimeLeftUseCase
) {

    operator fun invoke(params: BuildReleaseCalendarParams): ReleaseCalendarSummary {
        val minDate = params.referenceDate.minusDays(PAST_WINDOW_DAYS)
        val maxDate = params.referenceDate.plusDays(FUTURE_WINDOW_DAYS)

        val progressByShowId = params.inProgressShows.associateBy { it.showTmdbId }
        val reminderByMediaKey = params.reminders.associateBy { reminder ->
            CalendarMediaKey(mediaId = reminder.mediaId, mediaType = reminder.mediaType)
        }

        val resolvedItems = LinkedHashMap<CalendarMediaKey, ReleaseCalendarItem>()

        // 1. Active reminders carry exact user-scheduled episode & movie dates
        for (reminder in params.reminders) {
            val parsedDate = parseDateSafely(reminder.airDate) ?: continue
            if (parsedDate.isBefore(minDate) || parsedDate.isAfter(maxDate)) continue

            val key = CalendarMediaKey(mediaId = reminder.mediaId, mediaType = reminder.mediaType)
            val showProgress = if (reminder.mediaType == MediaType.Tv) {
                progressByShowId[reminder.mediaId]
            } else {
                null
            }
            val scheduleHint = if (reminder.mediaType == MediaType.Tv) {
                params.tvScheduleHints[reminder.mediaId]
            } else {
                null
            }
            val bingeEstimate = if (reminder.mediaType == MediaType.Tv && showProgress != null) {
                computeBingeTimeLeftUseCase(
                    BingeTimeParams(
                        totalEpisodes = maxOf(
                            showProgress.totalAired,
                            scheduleHint?.totalAiredEpisodes ?: 0
                        ),
                        watchedEpisodes = showProgress.totalCompleted,
                        averageRuntimeMinutes = scheduleHint?.averageRuntimeMinutes
                    )
                )
            } else {
                null
            }

            resolvedItems[key] = ReleaseCalendarItem(
                mediaId = reminder.mediaId,
                mediaType = reminder.mediaType,
                itemType = when (reminder.reminderType) {
                    ReminderType.MOVIE_RELEASE -> ReleaseCalendarItemType.MOVIE_RELEASE
                    ReminderType.TV_EPISODE -> ReleaseCalendarItemType.TV_EPISODE
                },
                source = ReleaseCalendarSource.REMINDER,
                title = reminder.mediaTitle,
                posterImageUrl = reminder.posterImageUrl,
                airDate = parsedDate,
                seasonNumber = reminder.seasonNumber,
                episodeNumber = reminder.episodeNumber,
                episodeTitle = reminder.episodeTitle,
                hasReminder = true,
                remainingEpisodes = bingeEstimate?.remainingEpisodes,
                averageRuntimeMinutes = bingeEstimate?.averageRuntimeMinutes
                    ?: scheduleHint?.averageRuntimeMinutes,
                isRuntimeEstimated = bingeEstimate?.isEstimated
                    ?: (scheduleHint?.averageRuntimeMinutes == null)
            )
        }

        // 2. Watchlist movie release dates (0 extra network calls)
        for (item in params.watchlistItems) {
            if (item.mediaType != MediaType.Movie) continue
            val parsedDate = parseDateSafely(item.releaseDate) ?: continue
            if (parsedDate.isBefore(minDate) || parsedDate.isAfter(maxDate)) continue

            val key = CalendarMediaKey(mediaId = item.mediaId, mediaType = MediaType.Movie)
            if (resolvedItems.containsKey(key)) continue

            resolvedItems[key] = ReleaseCalendarItem(
                mediaId = item.mediaId,
                mediaType = MediaType.Movie,
                itemType = ReleaseCalendarItemType.MOVIE_RELEASE,
                source = ReleaseCalendarSource.WATCHLIST,
                title = item.title,
                posterImageUrl = item.posterImageUrl,
                airDate = parsedDate,
                hasReminder = reminderByMediaKey.containsKey(key)
            )
        }

        // 3. Enriched TMDB upcoming episode hints for tracked / watchlisted TV shows
        for (scheduleHint in params.tvScheduleHints.values) {
            val nextDate = scheduleHint.nextEpisodeAirDate ?: continue
            if (nextDate.isBefore(minDate) || nextDate.isAfter(maxDate)) continue

            val key = CalendarMediaKey(mediaId = scheduleHint.showId, mediaType = MediaType.Tv)
            if (resolvedItems.containsKey(key)) continue

            val showProgress = progressByShowId[scheduleHint.showId]
            val bingeEstimate = if (showProgress != null) {
                computeBingeTimeLeftUseCase(
                    BingeTimeParams(
                        totalEpisodes = maxOf(
                            showProgress.totalAired,
                            scheduleHint.totalAiredEpisodes ?: 0
                        ),
                        watchedEpisodes = showProgress.totalCompleted,
                        averageRuntimeMinutes = scheduleHint.averageRuntimeMinutes
                    )
                )
            } else {
                null
            }

            resolvedItems[key] = ReleaseCalendarItem(
                mediaId = scheduleHint.showId,
                mediaType = MediaType.Tv,
                itemType = ReleaseCalendarItemType.TV_EPISODE,
                source = ReleaseCalendarSource.LIVE_TMDB,
                title = scheduleHint.title,
                posterImageUrl = scheduleHint.posterImageUrl,
                airDate = nextDate,
                seasonNumber = scheduleHint.nextSeasonNumber,
                episodeNumber = scheduleHint.nextEpisodeNumber,
                episodeTitle = scheduleHint.nextEpisodeTitle,
                hasReminder = reminderByMediaKey.containsKey(key),
                remainingEpisodes = bingeEstimate?.remainingEpisodes,
                averageRuntimeMinutes = bingeEstimate?.averageRuntimeMinutes
                    ?: scheduleHint.averageRuntimeMinutes,
                isRuntimeEstimated = bingeEstimate?.isEstimated
                    ?: (scheduleHint.averageRuntimeMinutes == null)
            )
        }

        val groupedItems = TreeMap<LocalDate, MutableList<ReleaseCalendarItem>>()
        var upcomingCount = 0
        var movieCount = 0
        var tvCount = 0

        for (calendarItem in resolvedItems.values) {
            groupedItems.getOrPut(calendarItem.airDate) { mutableListOf() }.add(calendarItem)
            if (!calendarItem.airDate.isBefore(params.referenceDate)) {
                upcomingCount++
            }
            when (calendarItem.itemType) {
                ReleaseCalendarItemType.MOVIE_RELEASE -> movieCount++
                ReleaseCalendarItemType.TV_EPISODE -> tvCount++
            }
        }

        val sortedItemsByDate = groupedItems.mapValues { entry ->
            entry.value.sortedWith(
                compareByDescending<ReleaseCalendarItem> { it.hasReminder }
                    .thenBy { it.itemType }
                    .thenBy { it.title }
            )
        }

        // 4. Binge time left across all in-progress shows
        val bingeSummaries = params.inProgressShows.mapNotNull { progress ->
            val hint = params.tvScheduleHints[progress.showTmdbId]
            val totalAired = maxOf(progress.totalAired, hint?.totalAiredEpisodes ?: 0)
            val estimate = computeBingeTimeLeftUseCase(
                BingeTimeParams(
                    totalEpisodes = totalAired,
                    watchedEpisodes = progress.totalCompleted,
                    averageRuntimeMinutes = hint?.averageRuntimeMinutes
                )
            ) ?: return@mapNotNull null

            if (!estimate.hasRemaining) return@mapNotNull null

            ShowBingeSummary(
                showId = progress.showTmdbId,
                title = progress.showTitle,
                posterImageUrl = hint?.posterImageUrl?.takeIf { it.isNotBlank() }
                    ?: progress.showPosterPath.orEmpty(),
                watchedEpisodes = estimate.watchedEpisodes,
                totalEpisodes = estimate.totalEpisodes,
                remainingEpisodes = estimate.remainingEpisodes,
                averageRuntimeMinutes = estimate.averageRuntimeMinutes,
                remainingMinutes = estimate.remainingMinutes,
                isEstimated = estimate.isEstimated
            )
        }.sortedBy { it.remainingMinutes }

        return ReleaseCalendarSummary(
            itemsByDate = sortedItemsByDate,
            bingeSummaries = bingeSummaries,
            totalUpcomingItems = upcomingCount,
            movieReleasesCount = movieCount,
            tvEpisodesCount = tvCount,
            totalBingeMinutesRemaining = bingeSummaries.sumOf { it.remainingMinutes },
            showsInProgressCount = bingeSummaries.size
        )
    }

    private fun parseDateSafely(rawDate: String): LocalDate? {
        val trimmed = rawDate.trim()
        if (trimmed.isEmpty()) return null
        val isoCandidate = trimmed.take(10)
        return DateUtils.parseIsoDate(isoCandidate)
    }

    companion object {
        const val PAST_WINDOW_DAYS = 30L
        const val FUTURE_WINDOW_DAYS = 180L
    }
}
