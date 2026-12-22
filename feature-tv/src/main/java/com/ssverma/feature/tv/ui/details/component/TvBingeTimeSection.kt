package com.ssverma.feature.tv.ui.details.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.tv.R
import com.ssverma.shared.domain.model.calendar.BingeTimeEstimate

@Immutable
data class TvBingeTimeUiState(
    val totalEpisodes: Int,
    val watchedEpisodes: Int,
    val remainingEpisodes: Int,
    val averageRuntimeMinutes: Int,
    val remainingMinutes: Int,
    val totalMinutes: Int,
    val isEstimated: Boolean,
    val hasRemaining: Boolean,
    val progressFraction: Float
)

fun BingeTimeEstimate.toUiState(): TvBingeTimeUiState {
    return TvBingeTimeUiState(
        totalEpisodes = totalEpisodes,
        watchedEpisodes = watchedEpisodes,
        remainingEpisodes = remainingEpisodes,
        averageRuntimeMinutes = averageRuntimeMinutes,
        remainingMinutes = remainingMinutes,
        totalMinutes = totalMinutes,
        isEstimated = isEstimated,
        hasRemaining = hasRemaining,
        progressFraction = progressFraction
    )
}

fun LazyListScope.tvBingeTimeSection(
    bingeTime: TvBingeTimeUiState?,
    modifier: Modifier = Modifier
) {
    if (bingeTime != null) {
        item(key = "tv_binge_time", contentType = "binge_time") {
            TvBingeTimeSection(
                bingeTime = bingeTime,
                modifier = modifier
            )
        }
    }
}

@Composable
fun TvBingeTimeSection(
    bingeTime: TvBingeTimeUiState,
    modifier: Modifier = Modifier
) {
    val isCaughtUp = !bingeTime.hasRemaining
    val displayedMinutes = if (bingeTime.watchedEpisodes > 0) {
        bingeTime.remainingMinutes
    } else {
        bingeTime.totalMinutes
    }
    val formattedDuration = formatBingeDuration(displayedMinutes)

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
                .padding(MaterialTheme.spacing.medium)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isCaughtUp) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (isCaughtUp) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.Schedule
                        },
                        contentDescription = stringResource(
                            id = if (isCaughtUp) {
                                R.string.binge_time_caught_up_title
                            } else {
                                R.string.binge_time_title
                            }
                        ),
                        tint = if (isCaughtUp) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier
                            .padding(MaterialTheme.spacing.small)
                            .size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            id = if (isCaughtUp) {
                                R.string.binge_time_caught_up_title
                            } else if (bingeTime.watchedEpisodes > 0) {
                                R.string.binge_time_left_format
                            } else {
                                R.string.binge_time_total_format
                            },
                            formattedDuration
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val subtitle = if (isCaughtUp) {
                        stringResource(
                            id = R.string.binge_time_all_episodes_done,
                            bingeTime.totalEpisodes
                        )
                    } else if (bingeTime.isEstimated) {
                        stringResource(
                            id = R.string.binge_time_episode_meta_estimated,
                            bingeTime.remainingEpisodes,
                            bingeTime.averageRuntimeMinutes
                        )
                    } else {
                        stringResource(
                            id = R.string.binge_time_episode_meta_exact,
                            bingeTime.remainingEpisodes,
                            bingeTime.averageRuntimeMinutes
                        )
                    }

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (bingeTime.watchedEpisodes > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = stringResource(
                                id = R.string.progress_eps_format,
                                bingeTime.watchedEpisodes,
                                bingeTime.totalEpisodes
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                horizontal = MaterialTheme.spacing.small,
                                vertical = MaterialTheme.spacing.extraSmall
                            )
                        )
                    }
                }
            }

            if (bingeTime.watchedEpisodes > 0) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
                LinearProgressIndicator(
                    progress = { bingeTime.progressFraction },
                    strokeCap = StrokeCap.Round,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}

@Composable
private fun formatBingeDuration(totalMinutes: Int): String {
    val safeMinutes = totalMinutes.coerceAtLeast(0)
    val hours = safeMinutes / 60
    val minutes = safeMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> stringResource(R.string.binge_duration_hm, hours, minutes)
        hours > 0 -> stringResource(R.string.binge_duration_h, hours)
        else -> stringResource(R.string.binge_duration_m, minutes)
    }
}
