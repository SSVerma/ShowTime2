package com.ssverma.feature.library.ui.calendar.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.size.Size
import com.ssverma.core.image.NetworkImage
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.library.R
import com.ssverma.feature.library.ui.calendar.ShowBingeUiModel

@Composable
fun CalendarOverviewMetricsRow(
    upcomingCount: Int,
    tvEpisodesCount: Int,
    movieReleasesCount: Int,
    totalBingeMinutes: Int,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium)
    ) {
        OverviewMetricPill(
            icon = Icons.Rounded.CalendarMonth,
            label = stringResource(R.string.calendar_stat_upcoming),
            value = upcomingCount.toString(),
            modifier = Modifier.weight(1f)
        )
        OverviewMetricPill(
            icon = Icons.Rounded.Tv,
            label = stringResource(R.string.calendar_stat_tv),
            value = tvEpisodesCount.toString(),
            modifier = Modifier.weight(1f)
        )
        OverviewMetricPill(
            icon = Icons.Rounded.Movie,
            label = stringResource(R.string.calendar_stat_movies),
            value = movieReleasesCount.toString(),
            modifier = Modifier.weight(1f)
        )
        OverviewMetricPill(
            icon = Icons.Rounded.Schedule,
            label = stringResource(R.string.calendar_stat_binge_left),
            value = formatCompactCalendarDuration(totalBingeMinutes),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun OverviewMetricPill(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(
                horizontal = MaterialTheme.spacing.extraSmall,
                vertical = MaterialTheme.spacing.small
            )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CalendarBingeShelf(
    bingeSummaries: List<ShowBingeUiModel>,
    onShowClick: (showId: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (bingeSummaries.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.medium)
        ) {
            Text(
                text = stringResource(R.string.calendar_binge_section_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = pluralStringResource(
                    id = R.plurals.calendar_binge_section_count,
                    count = bingeSummaries.size,
                    bingeSummaries.size
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))

        LazyRow(
            contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
        ) {
            items(
                items = bingeSummaries,
                key = { summary -> summary.showId },
                contentType = { "binge_show_card" }
            ) { summary ->
                BingeShowCard(
                    summary = summary,
                    onClick = { onShowClick(summary.showId) }
                )
            }
        }
    }
}

@Composable
private fun BingeShowCard(
    summary: ShowBingeUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val durationText = formatCalendarDuration(summary.remainingMinutes)
    val leftLabel = if (summary.isEstimated) {
        stringResource(R.string.calendar_binge_left_estimated, durationText)
    } else {
        stringResource(R.string.calendar_binge_left_short, durationText)
    }

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        modifier = modifier.width(220.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.small)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .width(46.dp)
                    .height(68.dp)
            ) {
                if (summary.posterImageUrl.isNotBlank()) {
                    NetworkImage(
                        url = summary.posterImageUrl,
                        contentDescription = summary.title,
                        contentScale = ContentScale.Crop,
                        targetSize = Size(138, 204),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
                Text(
                    text = leftLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.calendar_binge_episodes_progress,
                        summary.watchedEpisodes,
                        summary.totalEpisodes
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
                LinearProgressIndicator(
                    progress = { summary.progressFraction },
                    strokeCap = StrokeCap.Round,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
internal fun formatCalendarDuration(totalMinutes: Int): String {
    val safeMinutes = totalMinutes.coerceAtLeast(0)
    val hours = safeMinutes / 60
    val minutes = safeMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> stringResource(R.string.calendar_duration_hm, hours, minutes)
        hours > 0 -> stringResource(R.string.calendar_duration_h, hours)
        else -> stringResource(R.string.calendar_duration_m, minutes)
    }
}

@Composable
internal fun formatCompactCalendarDuration(totalMinutes: Int): String {
    val safeMinutes = totalMinutes.coerceAtLeast(0)
    val hours = safeMinutes / 60
    val minutes = safeMinutes % 60
    return when {
        hours >= 10 -> stringResource(R.string.calendar_duration_h, hours)
        hours > 0 && minutes > 0 -> stringResource(R.string.calendar_duration_hm, hours, minutes)
        hours > 0 -> stringResource(R.string.calendar_duration_h, hours)
        else -> stringResource(R.string.calendar_duration_m, minutes)
    }
}
