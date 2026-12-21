package com.ssverma.feature.tv.ui.details.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ssverma.core.ui.UiState
import com.ssverma.core.ui.layout.Section
import com.ssverma.core.ui.layout.SectionHeader
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.tv.R
import com.ssverma.feature.tv.domain.failure.TvSeasonFailure
import com.ssverma.feature.tv.domain.model.HeatmapEpisodeCell
import com.ssverma.feature.tv.domain.model.SeriesRatingHeatmap
import com.ssverma.shared.ui.component.section.SectionDefaults.SectionContentHeaderSpacing

fun LazyListScope.tvSeriesHeatmapSection(
    heatmapState: UiState<SeriesRatingHeatmap, TvSeasonFailure>,
    isLoadingAllSeasons: Boolean,
    onRetry: () -> Unit,
    onLoadAllSeasons: () -> Unit,
    onOpenEpisodeDetails: (HeatmapEpisodeCell) -> Unit,
    modifier: Modifier = Modifier
) {
    if (heatmapState is UiState.Idle) return
    if (heatmapState is UiState.Success && heatmapState.data.ratedEpisodeCount == 0) return

    item(key = "tv_series_heatmap", contentType = "series_heatmap") {
        TvSeriesHeatmapSection(
            heatmapState = heatmapState,
            isLoadingAllSeasons = isLoadingAllSeasons,
            onRetry = onRetry,
            onLoadAllSeasons = onLoadAllSeasons,
            onOpenEpisodeDetails = onOpenEpisodeDetails,
            modifier = modifier
        )
    }
}

@Composable
private fun TvSeriesHeatmapSection(
    heatmapState: UiState<SeriesRatingHeatmap, TvSeasonFailure>,
    isLoadingAllSeasons: Boolean,
    onRetry: () -> Unit,
    onLoadAllSeasons: () -> Unit,
    onOpenEpisodeDetails: (HeatmapEpisodeCell) -> Unit,
    modifier: Modifier = Modifier
) {
    val successHeatmap = (heatmapState as? UiState.Success)?.data

    Section(
        sectionHeader = {
            SectionHeader(
                title = stringResource(id = R.string.episode_ratings_title),
                trailingContent = successHeatmap?.let { heatmap ->
                    {
                        HeaderRatingSummary(heatmap = heatmap)
                    }
                },
                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium)
            )
        },
        headerContentSpacing = SectionContentHeaderSpacing,
        modifier = modifier
    ) {
        val horizontalPaddingModifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium)

        when (heatmapState) {
            UiState.Idle -> Unit

            UiState.Loading -> {
                SeriesHeatmapShimmer(modifier = horizontalPaddingModifier)
            }

            is UiState.Error -> {
                SeriesHeatmapErrorCard(
                    onRetry = onRetry,
                    modifier = horizontalPaddingModifier
                )
            }

            is UiState.Success -> {
                SeriesHeatmapSuccessCard(
                    heatmap = heatmapState.data,
                    isLoadingAllSeasons = isLoadingAllSeasons,
                    onLoadAllSeasons = onLoadAllSeasons,
                    onOpenEpisodeDetails = onOpenEpisodeDetails,
                    modifier = horizontalPaddingModifier
                )
            }
        }
    }
}

@Composable
private fun HeaderRatingSummary(
    heatmap: SeriesRatingHeatmap
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (heatmap.formattedOverallAverage.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(
                    id = R.string.series_graph_header_avg,
                    heatmap.formattedOverallAverage
                ),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SeriesHeatmapSuccessCard(
    heatmap: SeriesRatingHeatmap,
    isLoadingAllSeasons: Boolean,
    onLoadAllSeasons: () -> Unit,
    onOpenEpisodeDetails: (HeatmapEpisodeCell) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedEpisode by remember(heatmap.totalRegularSeasons, heatmap.seasons.size) {
        mutableStateOf(heatmap.highestRatedEpisode)
    }
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val hasSparkline = remember(heatmap.seasons) {
        heatmap.seasons.count { row -> row.averageRating != null } >= 2
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Symmetrical 2-column top metrics strip
            SeriesMetricsStrip(
                heatmap = heatmap,
                onSelectBestEpisode = { bestEpisode -> selectedEpisode = bestEpisode }
            )

            HorizontalDivider(color = dividerColor)

            // 2. Season trajectory sparkline (multi-season shows only)
            if (hasSparkline) {
                SeasonTrendSparkline(
                    seasons = heatmap.seasons,
                    modifier = Modifier.padding(
                        horizontal = MaterialTheme.spacing.medium,
                        vertical = 12.dp
                    )
                )
                HorizontalDivider(color = dividerColor)
            }

            // 3. Episode rating matrix + quiet legend footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.spacing.medium, vertical = 14.dp)
            ) {
                EpisodeHeatmapGrid(
                    seasons = heatmap.seasons,
                    maxEpisodeCount = heatmap.maxEpisodeCount,
                    selectedEpisode = selectedEpisode,
                    onEpisodeSelected = { tappedEpisode ->
                        selectedEpisode = if (
                            selectedEpisode?.seasonNumber == tappedEpisode.seasonNumber &&
                            selectedEpisode?.episodeNumber == tappedEpisode.episodeNumber
                        ) {
                            null
                        } else {
                            tappedEpisode
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SeriesHeatmapLegend()
            }

            // 4. Flat full-width selected episode detail row
            AnimatedVisibility(
                visible = selectedEpisode != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                selectedEpisode?.let { episodeCell ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = dividerColor)
                        SelectedEpisodeDetailRow(
                            episodeCell = episodeCell,
                            onOpenEpisodeDetails = onOpenEpisodeDetails
                        )
                    }
                }
            }

            // 5. Optional footer to load remaining seasons
            if (heatmap.hasMoreSeasons) {
                HorizontalDivider(color = dividerColor)
                TextButton(
                    onClick = onLoadAllSeasons,
                    enabled = !isLoadingAllSeasons,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MaterialTheme.spacing.small, vertical = 4.dp)
                ) {
                    if (isLoadingAllSeasons) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
                        Text(
                            text = stringResource(id = R.string.series_graph_loading_all_seasons),
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Text(
                            text = stringResource(
                                id = R.string.series_graph_load_all_seasons,
                                heatmap.totalRegularSeasons
                            ),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesMetricsStrip(
    heatmap: SeriesRatingHeatmap,
    onSelectBestEpisode: (HeatmapEpisodeCell) -> Unit
) {
    val bestEpisode = heatmap.highestRatedEpisode
    val topSeason = heatmap.topSeason
    val showTopSeason = heatmap.seasons.size >= 2 && topSeason != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        if (bestEpisode != null) {
            val bestTierColors = SeriesHeatmapPalette.colorsForTier(bestEpisode.tier)
            Surface(
                onClick = { onSelectBestEpisode(bestEpisode) },
                color = Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(
                        horizontal = MaterialTheme.spacing.medium,
                        vertical = 12.dp
                    )
                ) {
                    Text(
                        text = stringResource(id = R.string.series_graph_metric_best_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(bestTierColors.containerColor)
                        )
                        Text(
                            text = stringResource(
                                id = R.string.episode_code,
                                bestEpisode.seasonNumber,
                                bestEpisode.episodeNumber
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = bestEpisode.formattedRating,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 10.dp)
                .width(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        )

        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = MaterialTheme.spacing.medium, vertical = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (showTopSeason) {
                    Text(
                        text = stringResource(id = R.string.series_graph_metric_top_season_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(
                                id = R.string.series_graph_season_number_label,
                                topSeason.seasonNumber
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = topSeason.formattedAverage,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Text(
                        text = stringResource(id = R.string.series_graph_metric_rated_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            id = R.string.series_graph_rated_of_total,
                            heatmap.ratedEpisodeCount,
                            heatmap.totalEpisodeCount
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun SeriesHeatmapErrorCard(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.medium)
        ) {
            Text(
                text = stringResource(id = R.string.series_graph_error_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(id = R.string.series_graph_retry),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
