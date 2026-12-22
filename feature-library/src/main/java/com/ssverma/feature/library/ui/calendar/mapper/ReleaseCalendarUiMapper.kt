package com.ssverma.feature.library.ui.calendar.mapper

import com.ssverma.feature.library.ui.calendar.CalendarDayCellUiModel
import com.ssverma.feature.library.ui.calendar.CalendarMediaFilter
import com.ssverma.feature.library.ui.calendar.CalendarViewMode
import com.ssverma.feature.library.ui.calendar.ReleaseCalendarItemUiModel
import com.ssverma.feature.library.ui.calendar.ReleaseCalendarUiState
import com.ssverma.feature.library.ui.calendar.ShowBingeUiModel
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarItem
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarItemType
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarSummary
import com.ssverma.shared.domain.utils.formatLocally
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

internal data class CalendarProjectionInput(
    val summary: ReleaseCalendarSummary,
    val viewMode: CalendarViewMode,
    val mediaFilter: CalendarMediaFilter,
    val visibleMonth: YearMonth,
    val selectedDate: LocalDate,
    val today: LocalDate,
    val isRefreshingSchedule: Boolean
)

/**
 * Pure presentation mapper transforming [ReleaseCalendarSummary] into a flat,
 * immutable [ReleaseCalendarUiState] off the main thread.
 */
internal class ReleaseCalendarUiMapper(
    private val monthFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()),
    private val weekRangeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
) {

    fun map(input: CalendarProjectionInput): ReleaseCalendarUiState {
        val filteredItemsByDate = input.summary.itemsByDate.mapValues { entry ->
            entry.value.filter { item -> matchesFilter(item, input.mediaFilter) }
        }.filterValues { items -> items.isNotEmpty() }

        val cells = buildCalendarCells(
            viewMode = input.viewMode,
            visibleMonth = input.visibleMonth,
            selectedDate = input.selectedDate,
            today = input.today,
            itemsByDate = filteredItemsByDate
        )

        val selectedItems = filteredItemsByDate[input.selectedDate].orEmpty()
            .map { item -> item.toUiModel() }

        val upcomingFallback = if (selectedItems.isEmpty()) {
            filteredItemsByDate.entries
                .asSequence()
                .filter { entry -> !entry.key.isBefore(input.today) }
                .flatMap { entry -> entry.value.asSequence() }
                .take(MAX_FALLBACK_UPCOMING_ITEMS)
                .map { item -> item.toUiModel() }
                .toList()
        } else {
            emptyList()
        }

        val bingeModels = input.summary.bingeSummaries.map { binge ->
            ShowBingeUiModel(
                showId = binge.showId,
                title = binge.title,
                posterImageUrl = binge.posterImageUrl,
                watchedEpisodes = binge.watchedEpisodes,
                totalEpisodes = binge.totalEpisodes,
                remainingEpisodes = binge.remainingEpisodes,
                averageRuntimeMinutes = binge.averageRuntimeMinutes,
                remainingMinutes = binge.remainingMinutes,
                isEstimated = binge.isEstimated,
                progressFraction = if (binge.totalEpisodes > 0) {
                    (binge.watchedEpisodes.toFloat() / binge.totalEpisodes.toFloat())
                        .coerceIn(0f, 1f)
                } else {
                    0f
                }
            )
        }

        return ReleaseCalendarUiState(
            viewMode = input.viewMode,
            mediaFilter = input.mediaFilter,
            visibleMonth = input.visibleMonth,
            selectedDate = input.selectedDate,
            today = input.today,
            headerLabel = formatHeaderLabel(
                viewMode = input.viewMode,
                visibleMonth = input.visibleMonth,
                selectedDate = input.selectedDate
            ),
            selectedDateLabel = input.selectedDate.formatLocally() ?: input.selectedDate.toString(),
            calendarCells = cells,
            selectedDayItems = selectedItems,
            upcomingFallbackItems = upcomingFallback,
            bingeSummaries = bingeModels,
            totalUpcomingItems = input.summary.totalUpcomingItems,
            movieReleasesCount = input.summary.movieReleasesCount,
            tvEpisodesCount = input.summary.tvEpisodesCount,
            totalBingeMinutesRemaining = input.summary.totalBingeMinutesRemaining,
            showsInProgressCount = input.summary.showsInProgressCount,
            isRefreshingSchedule = input.isRefreshingSchedule
        )
    }

    fun formatMonthLabel(date: LocalDate): String = date.format(monthFormatter)

    private fun matchesFilter(item: ReleaseCalendarItem, filter: CalendarMediaFilter): Boolean {
        return when (filter) {
            CalendarMediaFilter.ALL -> true
            CalendarMediaFilter.TV -> item.itemType == ReleaseCalendarItemType.TV_EPISODE
            CalendarMediaFilter.MOVIE -> item.itemType == ReleaseCalendarItemType.MOVIE_RELEASE
        }
    }

    private fun buildCalendarCells(
        viewMode: CalendarViewMode,
        visibleMonth: YearMonth,
        selectedDate: LocalDate,
        today: LocalDate,
        itemsByDate: Map<LocalDate, List<ReleaseCalendarItem>>
    ): List<CalendarDayCellUiModel> {
        val dates = when (viewMode) {
            CalendarViewMode.MONTH -> {
                val firstOfMonth = visibleMonth.atDay(1)
                val gridStart =
                    firstOfMonth.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val lastOfMonth = visibleMonth.atEndOfMonth()
                val gridEnd = lastOfMonth.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                val totalDays = ChronoUnit.DAYS.between(gridStart, gridEnd).toInt() + 1
                (0 until totalDays).map { offset -> gridStart.plusDays(offset.toLong()) }
            }

            CalendarViewMode.WEEK -> {
                val weekStart =
                    selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                (0 until 7).map { offset -> weekStart.plusDays(offset.toLong()) }
            }
        }

        return dates.map { date ->
            val dayItems = itemsByDate[date].orEmpty()
            CalendarDayCellUiModel(
                date = date,
                dayNumber = date.dayOfMonth,
                isCurrentMonth = viewMode == CalendarViewMode.WEEK ||
                        YearMonth.from(date) == visibleMonth,
                isToday = date == today,
                isSelected = date == selectedDate,
                movieCount = dayItems.count { item ->
                    item.itemType == ReleaseCalendarItemType.MOVIE_RELEASE
                },
                tvCount = dayItems.count { item ->
                    item.itemType == ReleaseCalendarItemType.TV_EPISODE
                },
                hasReminder = dayItems.any { item -> item.hasReminder },
                previewPosterUrl = dayItems
                    .firstOrNull { item -> item.posterImageUrl.isNotBlank() }
                    ?.posterImageUrl
            )
        }
    }

    private fun formatHeaderLabel(
        viewMode: CalendarViewMode,
        visibleMonth: YearMonth,
        selectedDate: LocalDate
    ): String {
        return when (viewMode) {
            CalendarViewMode.MONTH -> visibleMonth.atDay(1).format(monthFormatter)
            CalendarViewMode.WEEK -> {
                val weekStart =
                    selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val weekEnd = weekStart.plusDays(6)
                "${weekStart.format(weekRangeFormatter)} - ${weekEnd.format(weekRangeFormatter)}"
            }
        }
    }

    private fun ReleaseCalendarItem.toUiModel(): ReleaseCalendarItemUiModel {
        return ReleaseCalendarItemUiModel(
            mediaId = mediaId,
            mediaType = mediaType,
            itemType = itemType,
            title = title,
            posterImageUrl = posterImageUrl,
            airDate = airDate,
            displayDate = airDate.formatLocally() ?: airDate.toString(),
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle,
            hasReminder = hasReminder,
            remainingEpisodes = remainingEpisodes,
            averageRuntimeMinutes = averageRuntimeMinutes,
            isRuntimeEstimated = isRuntimeEstimated
        )
    }

    companion object {
        private const val MAX_FALLBACK_UPCOMING_ITEMS = 6
    }
}
