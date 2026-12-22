package com.ssverma.feature.library.ui.calendar

import androidx.compose.runtime.Immutable
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarItemType
import java.time.LocalDate
import java.time.YearMonth

enum class CalendarViewMode {
    MONTH,
    WEEK
}

enum class CalendarMediaFilter {
    ALL,
    TV,
    MOVIE
}

@Immutable
data class CalendarDayCellUiModel(
    val date: LocalDate,
    val dayNumber: Int,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isSelected: Boolean,
    val movieCount: Int,
    val tvCount: Int,
    val hasReminder: Boolean,
    val previewPosterUrl: String?
) {
    val totalCount: Int
        get() = movieCount + tvCount
}

@Immutable
data class ReleaseCalendarItemUiModel(
    val mediaId: Int,
    val mediaType: MediaType,
    val itemType: ReleaseCalendarItemType,
    val title: String,
    val posterImageUrl: String,
    val airDate: LocalDate,
    val displayDate: String,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val episodeTitle: String?,
    val hasReminder: Boolean,
    val remainingEpisodes: Int?,
    val averageRuntimeMinutes: Int?,
    val isRuntimeEstimated: Boolean
)

@Immutable
data class ShowBingeUiModel(
    val showId: Int,
    val title: String,
    val posterImageUrl: String,
    val watchedEpisodes: Int,
    val totalEpisodes: Int,
    val remainingEpisodes: Int,
    val averageRuntimeMinutes: Int,
    val remainingMinutes: Int,
    val isEstimated: Boolean,
    val progressFraction: Float
)

@Immutable
data class ReleaseCalendarUiState(
    val viewMode: CalendarViewMode = CalendarViewMode.MONTH,
    val mediaFilter: CalendarMediaFilter = CalendarMediaFilter.ALL,
    val visibleMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val headerLabel: String = "",
    val selectedDateLabel: String = "",
    val calendarCells: List<CalendarDayCellUiModel> = emptyList(),
    val selectedDayItems: List<ReleaseCalendarItemUiModel> = emptyList(),
    val upcomingFallbackItems: List<ReleaseCalendarItemUiModel> = emptyList(),
    val bingeSummaries: List<ShowBingeUiModel> = emptyList(),
    val totalUpcomingItems: Int = 0,
    val movieReleasesCount: Int = 0,
    val tvEpisodesCount: Int = 0,
    val totalBingeMinutesRemaining: Int = 0,
    val showsInProgressCount: Int = 0,
    val isRefreshingSchedule: Boolean = false
) {
    val hasAnyContent: Boolean
        get() = totalUpcomingItems > 0 ||
                movieReleasesCount > 0 ||
                tvEpisodesCount > 0 ||
                bingeSummaries.isNotEmpty()
}
