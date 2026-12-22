package com.ssverma.feature.library.ui.calendar.mapper

import com.ssverma.feature.library.ui.calendar.CalendarMediaFilter
import com.ssverma.feature.library.ui.calendar.CalendarViewMode
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarItem
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarItemType
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarSource
import com.ssverma.shared.domain.model.calendar.ReleaseCalendarSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class ReleaseCalendarUiMapperTest {

    private val mapper = ReleaseCalendarUiMapper(
        monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US),
        weekRangeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    )
    private val today = LocalDate.of(2026, 12, 22)

    private fun sampleItem(
        mediaId: Int,
        airDate: LocalDate,
        itemType: ReleaseCalendarItemType = ReleaseCalendarItemType.TV_EPISODE,
        hasReminder: Boolean = false
    ): ReleaseCalendarItem {
        val mediaType = if (itemType == ReleaseCalendarItemType.TV_EPISODE) {
            MediaType.Tv
        } else {
            MediaType.Movie
        }
        return ReleaseCalendarItem(
            mediaId = mediaId,
            mediaType = mediaType,
            itemType = itemType,
            source = ReleaseCalendarSource.LIVE_TMDB,
            title = "Title $mediaId",
            posterImageUrl = "https://image.tmdb.org/t/p/w500/$mediaId.jpg",
            airDate = airDate,
            hasReminder = hasReminder
        )
    }

    @Test
    fun `month grid starts on Monday, ends on Sunday, and marks current month accurately`() {
        val dec2026 = YearMonth.of(2026, 12)
        val summary = ReleaseCalendarSummary(
            itemsByDate = mapOf(
                LocalDate.of(2026, 12, 25) to listOf(sampleItem(1, LocalDate.of(2026, 12, 25)))
            ),
            bingeSummaries = emptyList(),
            totalUpcomingItems = 1,
            movieReleasesCount = 0,
            tvEpisodesCount = 1,
            totalBingeMinutesRemaining = 0,
            showsInProgressCount = 0
        )

        val state = mapper.map(
            CalendarProjectionInput(
                summary = summary,
                viewMode = CalendarViewMode.MONTH,
                mediaFilter = CalendarMediaFilter.ALL,
                visibleMonth = dec2026,
                selectedDate = today,
                today = today,
                isRefreshingSchedule = false
            )
        )

        assertEquals("December 2026", state.headerLabel)
        assertEquals(DayOfWeek.MONDAY, state.calendarCells.first().date.dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, state.calendarCells.last().date.dayOfWeek)
        assertEquals(35, state.calendarCells.size)
        // Nov 30 is padding from previous month
        assertFalse(state.calendarCells.first().isCurrentMonth)
        // Dec 25 has 1 TV episode
        val christmasCell = state.calendarCells.first { it.date == LocalDate.of(2026, 12, 25) }
        assertEquals(1, christmasCell.tvCount)
        assertTrue(christmasCell.isCurrentMonth)
        assertFalse(christmasCell.previewPosterUrl.isNullOrBlank())
    }

    @Test
    fun `week view renders 7 days starting Monday with formatted range header`() {
        val summary = ReleaseCalendarSummary(
            itemsByDate = emptyMap(),
            bingeSummaries = emptyList(),
            totalUpcomingItems = 0,
            movieReleasesCount = 0,
            tvEpisodesCount = 0,
            totalBingeMinutesRemaining = 0,
            showsInProgressCount = 0
        )

        val state = mapper.map(
            CalendarProjectionInput(
                summary = summary,
                viewMode = CalendarViewMode.WEEK,
                mediaFilter = CalendarMediaFilter.ALL,
                visibleMonth = YearMonth.from(today),
                selectedDate = today,
                today = today,
                isRefreshingSchedule = false
            )
        )

        assertEquals(7, state.calendarCells.size)
        assertEquals("Dec 21 - Dec 27", state.headerLabel)
        assertEquals(LocalDate.of(2026, 12, 21), state.calendarCells.first().date)
        assertEquals(LocalDate.of(2026, 12, 27), state.calendarCells.last().date)
    }

    @Test
    fun `populates upcoming fallback when selected date is empty and applies media filter`() {
        val nextTvDate = today.plusDays(3)
        val nextMovieDate = today.plusDays(5)
        val summary = ReleaseCalendarSummary(
            itemsByDate = mapOf(
                nextTvDate to listOf(
                    sampleItem(
                        10,
                        nextTvDate,
                        ReleaseCalendarItemType.TV_EPISODE
                    )
                ),
                nextMovieDate to listOf(
                    sampleItem(20, nextMovieDate, ReleaseCalendarItemType.MOVIE_RELEASE)
                )
            ),
            bingeSummaries = emptyList(),
            totalUpcomingItems = 2,
            movieReleasesCount = 1,
            tvEpisodesCount = 1,
            totalBingeMinutesRemaining = 0,
            showsInProgressCount = 0
        )

        val moviesOnlyState = mapper.map(
            CalendarProjectionInput(
                summary = summary,
                viewMode = CalendarViewMode.MONTH,
                mediaFilter = CalendarMediaFilter.MOVIE,
                visibleMonth = YearMonth.from(today),
                selectedDate = today,
                today = today,
                isRefreshingSchedule = false
            )
        )

        assertTrue(moviesOnlyState.selectedDayItems.isEmpty())
        assertEquals(1, moviesOnlyState.upcomingFallbackItems.size)
        assertEquals(20, moviesOnlyState.upcomingFallbackItems.first().mediaId)
    }
}
