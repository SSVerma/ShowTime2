package com.ssverma.feature.library.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ssverma.api.service.tmdb.TmdbApiService
import com.ssverma.api.service.tmdb.convertToTmdbPosterUrl
import com.ssverma.core.networking.adapter.ApiResponse
import com.ssverma.feature.library.ui.calendar.cache.TvScheduleHintCache
import com.ssverma.feature.library.ui.calendar.mapper.CalendarProjectionInput
import com.ssverma.feature.library.ui.calendar.mapper.ReleaseCalendarUiMapper
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.calendar.TvScheduleHint
import com.ssverma.shared.domain.model.library.SavedMediaItem
import com.ssverma.shared.domain.model.trakt.TraktUpNextEpisode
import com.ssverma.shared.domain.repository.LibraryRepository
import com.ssverma.shared.domain.repository.ReminderRepository
import com.ssverma.shared.domain.repository.TraktSyncRepository
import com.ssverma.shared.domain.usecase.calendar.BuildReleaseCalendarParams
import com.ssverma.shared.domain.usecase.calendar.BuildReleaseCalendarUseCase
import com.ssverma.shared.domain.utils.DateUtils
import com.ssverma.shared.domain.utils.formatLocally
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

private data class CalendarControlState(
    val viewMode: CalendarViewMode = CalendarViewMode.MONTH,
    val mediaFilter: CalendarMediaFilter = CalendarMediaFilter.ALL,
    val visibleMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val isRefreshingSchedule: Boolean = false
)

@HiltViewModel
class ReleaseCalendarViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val reminderRepository: ReminderRepository,
    private val traktSyncRepository: TraktSyncRepository,
    private val tmdbApiService: TmdbApiService,
    private val buildReleaseCalendarUseCase: BuildReleaseCalendarUseCase,
    private val scheduleHintCache: TvScheduleHintCache
) : ViewModel() {

    private val today: LocalDate = LocalDate.now()
    private val uiMapper = ReleaseCalendarUiMapper()

    private val _controls = MutableStateFlow(
        CalendarControlState(
            visibleMonth = YearMonth.from(today),
            selectedDate = today
        )
    )
    private val _tvScheduleHints = MutableStateFlow(scheduleHintCache.snapshot())

    private var refreshJob: Job? = null

    val uiState: StateFlow<ReleaseCalendarUiState> = combine(
        libraryRepository.getAllWatchlist(),
        reminderRepository.getActiveReminders(),
        traktSyncRepository.getUpNextQueueFlow(),
        _tvScheduleHints,
        _controls
    ) { watchlistItems, reminders, inProgressShows, tvHints, controls ->
        val summary = buildReleaseCalendarUseCase(
            BuildReleaseCalendarParams(
                watchlistItems = watchlistItems,
                reminders = reminders,
                inProgressShows = inProgressShows,
                tvScheduleHints = tvHints,
                referenceDate = today
            )
        )
        uiMapper.map(
            CalendarProjectionInput(
                summary = summary,
                viewMode = controls.viewMode,
                mediaFilter = controls.mediaFilter,
                visibleMonth = controls.visibleMonth,
                selectedDate = controls.selectedDate,
                today = today,
                isRefreshingSchedule = controls.isRefreshingSchedule
            )
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReleaseCalendarUiState(
                visibleMonth = YearMonth.from(today),
                selectedDate = today,
                today = today,
                headerLabel = uiMapper.formatMonthLabel(today),
                selectedDateLabel = today.formatLocally() ?: today.toString()
            )
        )

    init {
        refreshTvSchedules(forceRefresh = false)
    }

    fun setViewMode(mode: CalendarViewMode) {
        _controls.update { current ->
            current.copy(
                viewMode = mode,
                visibleMonth = YearMonth.from(current.selectedDate)
            )
        }
    }

    fun setMediaFilter(filter: CalendarMediaFilter) {
        _controls.update { current -> current.copy(mediaFilter = filter) }
    }

    fun selectDate(date: LocalDate) {
        _controls.update { current ->
            current.copy(
                selectedDate = date,
                visibleMonth = YearMonth.from(date)
            )
        }
    }

    fun jumpToToday() {
        _controls.update { current ->
            current.copy(
                selectedDate = today,
                visibleMonth = YearMonth.from(today)
            )
        }
    }

    fun movePreviousPeriod() {
        _controls.update { current ->
            when (current.viewMode) {
                CalendarViewMode.MONTH -> {
                    val previousMonth = current.visibleMonth.minusMonths(1)
                    val targetDate = if (previousMonth == YearMonth.from(today)) {
                        today
                    } else {
                        previousMonth.atDay(1)
                    }
                    current.copy(visibleMonth = previousMonth, selectedDate = targetDate)
                }

                CalendarViewMode.WEEK -> {
                    val previousDate = current.selectedDate.minusWeeks(1)
                    current.copy(
                        selectedDate = previousDate,
                        visibleMonth = YearMonth.from(previousDate)
                    )
                }
            }
        }
    }

    fun moveNextPeriod() {
        _controls.update { current ->
            when (current.viewMode) {
                CalendarViewMode.MONTH -> {
                    val nextMonth = current.visibleMonth.plusMonths(1)
                    val targetDate = if (nextMonth == YearMonth.from(today)) {
                        today
                    } else {
                        nextMonth.atDay(1)
                    }
                    current.copy(visibleMonth = nextMonth, selectedDate = targetDate)
                }

                CalendarViewMode.WEEK -> {
                    val nextDate = current.selectedDate.plusWeeks(1)
                    current.copy(
                        selectedDate = nextDate,
                        visibleMonth = YearMonth.from(nextDate)
                    )
                }
            }
        }
    }

    fun refreshSchedule() {
        refreshTvSchedules(forceRefresh = true)
    }

    private fun refreshTvSchedules(forceRefresh: Boolean) {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val watchlistItems = libraryRepository.getAllWatchlist().first()
            val inProgressShows = traktSyncRepository.getUpNextQueueFlow().first()
            val candidateIds = resolveTvCandidateIds(
                inProgressShows = inProgressShows,
                watchlistItems = watchlistItems
            )
            if (candidateIds.isEmpty()) return@launch

            val staleIds = candidateIds.filter { showId ->
                forceRefresh || scheduleHintCache.get(showId) == null
            }

            if (staleIds.isEmpty()) {
                _tvScheduleHints.value = scheduleHintCache.snapshot()
                return@launch
            }

            _controls.update { current -> current.copy(isRefreshingSchedule = true) }
            try {
                withContext(Dispatchers.IO) {
                    for (showId in staleIds) {
                        val hint = fetchTvScheduleHint(showId) ?: continue
                        scheduleHintCache.put(hint)
                    }
                }
                _tvScheduleHints.value = scheduleHintCache.snapshot()
            } finally {
                _controls.update { current -> current.copy(isRefreshingSchedule = false) }
            }
        }
    }

    private suspend fun fetchTvScheduleHint(showId: Int): TvScheduleHint? {
        return try {
            val response = tmdbApiService.getTvShowDetails(
                tvShowId = showId,
                queryMap = emptyMap()
            )
            if (response !is ApiResponse.Success) return null
            val remoteShow = response.body
            val nextEpisode = remoteShow.nextEpisodeToAir
            val parsedAirDate = nextEpisode?.airDate
                ?.takeIf { raw -> raw.isNotBlank() }
                ?.let { raw -> DateUtils.parseIsoDate(raw.take(10)) }
            val avgRuntime = remoteShow.episodeRunTime
                ?.filter { runtime -> runtime > 0 }
                ?.average()
                ?.toInt()
                ?.takeIf { runtime -> runtime > 0 }
                ?: remoteShow.lastEpisodeToAir?.runtime?.takeIf { runtime -> runtime > 0 }
                ?: nextEpisode?.runtime?.takeIf { runtime -> runtime > 0 }

            TvScheduleHint(
                showId = remoteShow.id,
                title = remoteShow.title.orEmpty(),
                posterImageUrl = remoteShow.posterPath.convertToTmdbPosterUrl(),
                nextEpisodeAirDate = parsedAirDate,
                nextSeasonNumber = nextEpisode?.seasonNumber,
                nextEpisodeNumber = nextEpisode?.episodeNumber,
                nextEpisodeTitle = nextEpisode?.title?.takeIf { title -> title.isNotBlank() },
                averageRuntimeMinutes = avgRuntime,
                totalAiredEpisodes = remoteShow.episodeCount.takeIf { count -> count > 0 }
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveTvCandidateIds(
        inProgressShows: List<TraktUpNextEpisode>,
        watchlistItems: List<SavedMediaItem>
    ): List<Int> {
        val orderedIds = LinkedHashSet<Int>()
        for (progress in inProgressShows) {
            orderedIds.add(progress.showTmdbId)
            if (orderedIds.size >= MAX_TV_ENRICH_COUNT) return orderedIds.toList()
        }
        for (item in watchlistItems) {
            if (item.mediaType == MediaType.Tv) {
                orderedIds.add(item.mediaId)
                if (orderedIds.size >= MAX_TV_ENRICH_COUNT) return orderedIds.toList()
            }
        }
        return orderedIds.toList()
    }

    companion object {
        private const val MAX_TV_ENRICH_COUNT = 10
    }
}
