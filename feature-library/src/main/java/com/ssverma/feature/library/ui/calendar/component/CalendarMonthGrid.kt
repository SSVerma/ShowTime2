package com.ssverma.feature.library.ui.calendar.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.size.Size
import com.ssverma.core.image.NetworkImage
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.library.R
import com.ssverma.feature.library.ui.calendar.CalendarDayCellUiModel
import com.ssverma.feature.library.ui.calendar.CalendarMediaFilter
import com.ssverma.feature.library.ui.calendar.CalendarViewMode
import java.time.LocalDate

@Composable
fun CalendarGridCard(
    headerLabel: String,
    viewMode: CalendarViewMode,
    mediaFilter: CalendarMediaFilter,
    calendarCells: List<CalendarDayCellUiModel>,
    onViewModeSelected: (CalendarViewMode) -> Unit,
    onMediaFilterSelected: (CalendarMediaFilter) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onTodayClick: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekDayLabels = listOf(
        stringResource(R.string.calendar_weekday_mon),
        stringResource(R.string.calendar_weekday_tue),
        stringResource(R.string.calendar_weekday_wed),
        stringResource(R.string.calendar_weekday_thu),
        stringResource(R.string.calendar_weekday_fri),
        stringResource(R.string.calendar_weekday_sat),
        stringResource(R.string.calendar_weekday_sun)
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.smallMedium)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onPreviousPeriod) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = stringResource(R.string.calendar_prev_period_cd)
                    )
                }

                Text(
                    text = headerLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                TextButton(onClick = onTodayClick) {
                    Text(
                        text = stringResource(R.string.calendar_today),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                IconButton(onClick = onNextPeriod) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.calendar_next_period_cd)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.spacing.extraSmall)
            ) {
                FilterChip(
                    selected = viewMode == CalendarViewMode.MONTH,
                    onClick = { onViewModeSelected(CalendarViewMode.MONTH) },
                    label = { Text(stringResource(R.string.calendar_mode_month)) }
                )
                FilterChip(
                    selected = viewMode == CalendarViewMode.WEEK,
                    onClick = { onViewModeSelected(CalendarViewMode.WEEK) },
                    label = { Text(stringResource(R.string.calendar_mode_week)) }
                )
                Spacer(modifier = Modifier.weight(1f))
                CalendarTypeDot(isTv = true)
                Text(
                    text = stringResource(R.string.calendar_stat_tv),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CalendarTypeDot(isTv = false)
                Text(
                    text = stringResource(R.string.calendar_stat_movies),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.spacing.extraSmall)
            ) {
                FilterChip(
                    selected = mediaFilter == CalendarMediaFilter.ALL,
                    onClick = { onMediaFilterSelected(CalendarMediaFilter.ALL) },
                    label = { Text(stringResource(R.string.calendar_filter_all)) }
                )
                FilterChip(
                    selected = mediaFilter == CalendarMediaFilter.TV,
                    onClick = { onMediaFilterSelected(CalendarMediaFilter.TV) },
                    label = { Text(stringResource(R.string.calendar_filter_tv)) }
                )
                FilterChip(
                    selected = mediaFilter == CalendarMediaFilter.MOVIE,
                    onClick = { onMediaFilterSelected(CalendarMediaFilter.MOVIE) },
                    label = { Text(stringResource(R.string.calendar_filter_movies)) }
                )
            }

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))

            Row(modifier = Modifier.fillMaxWidth()) {
                for (dayLabel in weekDayLabels) {
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))

            val weeks = calendarCells.chunked(7)
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
                for (week in weeks) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (cell in week) {
                            CalendarDayCell(
                                cell = cell,
                                onClick = { onDateSelected(cell.date) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    cell: CalendarDayCellUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accessibilityDescription = if (cell.totalCount > 0) {
        stringResource(R.string.calendar_day_cd, cell.dayNumber, cell.totalCount)
    } else {
        stringResource(R.string.calendar_day_empty_cd, cell.dayNumber)
    }

    val borderStroke = when {
        cell.isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        cell.isToday -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        cell.hasReminder -> BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
        )

        else -> null
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = when {
            cell.isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            cell.totalCount > 0 -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        border = borderStroke,
        modifier = modifier
            .aspectRatio(0.82f)
            .alpha(if (cell.isCurrentMonth) 1f else 0.35f)
            .semantics { contentDescription = accessibilityDescription }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!cell.previewPosterUrl.isNullOrBlank()) {
                NetworkImage(
                    url = cell.previewPosterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    targetSize = Size(96, 128),
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.32f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.48f))
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (!cell.previewPosterUrl.isNullOrBlank()) {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0f)
                    }
                ) {
                    Text(
                        text = cell.dayNumber.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (cell.isSelected || cell.isToday || cell.totalCount > 0) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Medium
                        },
                        color = when {
                            cell.isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                            cell.isToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }

                if (cell.totalCount > 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (cell.tvCount > 0) {
                            CalendarTypeDot(isTv = true)
                        }
                        if (cell.movieCount > 0) {
                            CalendarTypeDot(isTv = false)
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun CalendarTypeDot(isTv: Boolean) {
    Box(
        modifier = Modifier
            .size(6.dp)
            .background(
                color = if (isTv) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.tertiary
                },
                shape = CircleShape
            )
    )
}
