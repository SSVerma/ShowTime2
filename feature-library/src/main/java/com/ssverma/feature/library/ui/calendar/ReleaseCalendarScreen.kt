package com.ssverma.feature.library.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.library.R
import com.ssverma.feature.library.ui.calendar.component.CalendarAgendaItemCard
import com.ssverma.feature.library.ui.calendar.component.CalendarBingeShelf
import com.ssverma.feature.library.ui.calendar.component.CalendarDayEmptyBanner
import com.ssverma.feature.library.ui.calendar.component.CalendarGlobalEmptyState
import com.ssverma.feature.library.ui.calendar.component.CalendarGridCard
import com.ssverma.feature.library.ui.calendar.component.CalendarOverviewMetricsRow
import com.ssverma.feature.library.ui.calendar.component.resolveCalendarItemClick
import java.time.LocalDate

@Composable
fun ReleaseCalendarScreen(
    onBackClick: () -> Unit,
    onOpenMovieDetails: (movieId: Int) -> Unit,
    onOpenTvShowDetails: (tvShowId: Int) -> Unit,
    onExploreClick: () -> Unit,
    viewModel: ReleaseCalendarViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ReleaseCalendarContent(
        uiState = uiState,
        onBackClick = onBackClick,
        onRefreshClick = viewModel::refreshSchedule,
        onViewModeSelected = viewModel::setViewMode,
        onMediaFilterSelected = viewModel::setMediaFilter,
        onPreviousPeriod = viewModel::movePreviousPeriod,
        onNextPeriod = viewModel::moveNextPeriod,
        onTodayClick = viewModel::jumpToToday,
        onDateSelected = viewModel::selectDate,
        onOpenMovieDetails = onOpenMovieDetails,
        onOpenTvShowDetails = onOpenTvShowDetails,
        onExploreClick = onExploreClick
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReleaseCalendarContent(
    uiState: ReleaseCalendarUiState,
    onBackClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onViewModeSelected: (CalendarViewMode) -> Unit,
    onMediaFilterSelected: (CalendarMediaFilter) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onTodayClick: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onOpenMovieDetails: (movieId: Int) -> Unit,
    onOpenTvShowDetails: (tvShowId: Int) -> Unit,
    onExploreClick: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.release_calendar_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.release_calendar_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefreshClick,
                        enabled = !uiState.isRefreshingSchedule
                    ) {
                        if (uiState.isRefreshingSchedule) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.calendar_refresh_cd)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = MaterialTheme.spacing.small,
                bottom = MaterialTheme.spacing.extraLarge
            ),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item(key = "calendar_metrics", contentType = "metrics") {
                CalendarOverviewMetricsRow(
                    upcomingCount = uiState.totalUpcomingItems,
                    tvEpisodesCount = uiState.tvEpisodesCount,
                    movieReleasesCount = uiState.movieReleasesCount,
                    totalBingeMinutes = uiState.totalBingeMinutesRemaining
                )
            }

            if (uiState.bingeSummaries.isNotEmpty()) {
                item(key = "calendar_binge_shelf", contentType = "binge_shelf") {
                    CalendarBingeShelf(
                        bingeSummaries = uiState.bingeSummaries,
                        onShowClick = onOpenTvShowDetails
                    )
                }
            }

            item(key = "calendar_grid", contentType = "calendar_grid") {
                CalendarGridCard(
                    headerLabel = uiState.headerLabel,
                    viewMode = uiState.viewMode,
                    mediaFilter = uiState.mediaFilter,
                    calendarCells = uiState.calendarCells,
                    onViewModeSelected = onViewModeSelected,
                    onMediaFilterSelected = onMediaFilterSelected,
                    onPreviousPeriod = onPreviousPeriod,
                    onNextPeriod = onNextPeriod,
                    onTodayClick = onTodayClick,
                    onDateSelected = onDateSelected
                )
            }

            if (!uiState.hasAnyContent) {
                item(key = "calendar_empty", contentType = "empty_state") {
                    CalendarGlobalEmptyState(onExploreClick = onExploreClick)
                }
            } else {
                item(key = "calendar_agenda_header", contentType = "agenda_header") {
                    Text(
                        text = uiState.selectedDateLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium)
                    )
                }

                if (uiState.selectedDayItems.isNotEmpty()) {
                    items(
                        items = uiState.selectedDayItems,
                        key = { item -> "${item.itemType.name}_${item.mediaId}_${item.airDate}" },
                        contentType = { "calendar_agenda_item" }
                    ) { item ->
                        CalendarAgendaItemCard(
                            item = item,
                            onClick = {
                                resolveCalendarItemClick(
                                    item = item,
                                    onOpenMovieDetails = onOpenMovieDetails,
                                    onOpenTvShowDetails = onOpenTvShowDetails
                                )
                            }
                        )
                    }
                } else {
                    item(key = "calendar_day_empty", contentType = "day_empty") {
                        CalendarDayEmptyBanner()
                    }

                    if (uiState.upcomingFallbackItems.isNotEmpty()) {
                        item(key = "calendar_upcoming_header", contentType = "agenda_header") {
                            Text(
                                text = stringResource(R.string.calendar_next_upcoming_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium)
                            )
                        }

                        items(
                            items = uiState.upcomingFallbackItems,
                            key = { item -> "upcoming_${item.itemType.name}_${item.mediaId}_${item.airDate}" },
                            contentType = { "calendar_agenda_item" }
                        ) { item ->
                            CalendarAgendaItemCard(
                                item = item,
                                onClick = {
                                    resolveCalendarItemClick(
                                        item = item,
                                        onOpenMovieDetails = onOpenMovieDetails,
                                        onOpenTvShowDetails = onOpenTvShowDetails
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
