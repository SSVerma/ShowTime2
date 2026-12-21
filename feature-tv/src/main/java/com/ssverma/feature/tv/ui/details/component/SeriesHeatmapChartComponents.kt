package com.ssverma.feature.tv.ui.details.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ssverma.core.ui.component.ShimmerPlaceholder
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.tv.R
import com.ssverma.feature.tv.domain.model.EpisodeRatingTier
import com.ssverma.feature.tv.domain.model.HeatmapEpisodeCell
import com.ssverma.feature.tv.domain.model.HeatmapSeasonRow

internal object SeriesHeatmapDefaults {
    val SeasonLabelWidth = 28.dp
    val SeasonColumnGap = 8.dp
    val CellWidth = 42.dp
    val CellHeight = 32.dp
    val HeaderRowHeight = 20.dp
    val CellGap = 6.dp
    val SparklineHeight = 48.dp
    val LegendSwatchSize = 7.dp
    val CellCornerRadius = 8.dp
}

@Composable
internal fun SeriesHeatmapLegend(
    modifier: Modifier = Modifier
) {
    val legendItems = remember {
        listOf(
            EpisodeRatingTier.Masterpiece to R.string.series_graph_legend_masterpiece,
            EpisodeRatingTier.Great to R.string.series_graph_legend_great,
            EpisodeRatingTier.Good to R.string.series_graph_legend_good,
            EpisodeRatingTier.Mixed to R.string.series_graph_legend_mixed,
            EpisodeRatingTier.Low to R.string.series_graph_legend_low
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        legendItems.forEach { (tier, labelResId) ->
            val swatchColors = SeriesHeatmapPalette.colorsForTier(tier)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(SeriesHeatmapDefaults.LegendSwatchSize)
                        .clip(CircleShape)
                        .background(swatchColors.containerColor)
                )
                Text(
                    text = stringResource(id = labelResId),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun SeasonTrendSparkline(
    seasons: List<HeatmapSeasonRow>,
    modifier: Modifier = Modifier
) {
    val ratedSeasons = remember(seasons) {
        seasons.filter { seasonRow -> seasonRow.averageRating != null }
    }
    if (ratedSeasons.size < 2) return

    val lineColor = MaterialTheme.colorScheme.primary
    val fillTopColor = lineColor.copy(alpha = 0.22f)
    val fillBottomColor = lineColor.copy(alpha = 0.02f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val dotCenterColor = MaterialTheme.colorScheme.surfaceContainer

    val ratings = remember(ratedSeasons) {
        ratedSeasons.map { seasonRow -> seasonRow.averageRating ?: 0f }
    }
    val minRating = remember(ratings) {
        ((ratings.minOrNull() ?: 5f) - 0.6f).coerceIn(1f, 9f)
    }
    val maxRating = remember(ratings) {
        ((ratings.maxOrNull() ?: 10f) + 0.4f).coerceIn(minRating + 1f, 10f)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(id = R.string.series_graph_season_trend),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(SeriesHeatmapDefaults.SparklineHeight)
        ) {
            val horizontalPadding = 10.dp.toPx()
            val verticalPadding = 8.dp.toPx()
            val usableWidth = (size.width - horizontalPadding * 2f).coerceAtLeast(1f)
            val usableHeight = (size.height - verticalPadding * 2f).coerceAtLeast(1f)
            val valueRange = (maxRating - minRating).coerceAtLeast(0.5f)

            listOf(0f, 0.5f, 1f).forEach { ratio ->
                val gridY = verticalPadding + usableHeight * ratio
                drawLine(
                    color = gridColor,
                    start = Offset(x = horizontalPadding, y = gridY),
                    end = Offset(x = size.width - horizontalPadding, y = gridY),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val stepX = if (ratedSeasons.size > 1) {
                usableWidth / (ratedSeasons.size - 1)
            } else {
                0f
            }

            val points = ratedSeasons.mapIndexed { pointIndex, seasonRow ->
                val ratingValue = seasonRow.averageRating ?: minRating
                val normalized = ((ratingValue - minRating) / valueRange).coerceIn(0f, 1f)
                Offset(
                    x = horizontalPadding + pointIndex * stepX,
                    y = verticalPadding + (1f - normalized) * usableHeight
                )
            }

            val linePath = Path().apply {
                points.forEachIndexed { pointIndex, point ->
                    if (pointIndex == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
                }
            }

            val areaPath = Path().apply {
                addPath(linePath)
                val lastPoint = points.last()
                val firstPoint = points.first()
                lineTo(lastPoint.x, size.height - verticalPadding)
                lineTo(firstPoint.x, size.height - verticalPadding)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(fillTopColor, fillBottomColor),
                    startY = verticalPadding,
                    endY = size.height - verticalPadding
                )
            )

            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            points.forEach { point ->
                drawCircle(
                    color = lineColor,
                    radius = 4.dp.toPx(),
                    center = point
                )
                drawCircle(
                    color = dotCenterColor,
                    radius = 1.8.dp.toPx(),
                    center = point
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        ) {
            val labelIndices = remember(ratedSeasons.size) {
                if (ratedSeasons.size <= 7) {
                    ratedSeasons.indices.toList()
                } else {
                    val lastIndex = ratedSeasons.lastIndex
                    val middleIndex = lastIndex / 2
                    listOf(0, middleIndex, lastIndex).distinct()
                }
            }
            labelIndices.forEach { seasonIndex ->
                val seasonRow = ratedSeasons[seasonIndex]
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(
                            id = R.string.series_graph_season_short,
                            seasonRow.seasonNumber
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = seasonRow.formattedAverage,
                        style = MaterialTheme.typography.labelSmall.copy(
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
internal fun EpisodeHeatmapGrid(
    seasons: List<HeatmapSeasonRow>,
    maxEpisodeCount: Int,
    selectedEpisode: HeatmapEpisodeCell?,
    onEpisodeSelected: (HeatmapEpisodeCell) -> Unit,
    modifier: Modifier = Modifier
) {
    val horizontalScrollState = rememberScrollState()
    val unratedText = stringResource(id = R.string.series_graph_unrated)

    Row(modifier = modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(SeriesHeatmapDefaults.CellGap),
            modifier = Modifier.width(SeriesHeatmapDefaults.SeasonLabelWidth)
        ) {
            Spacer(modifier = Modifier.height(SeriesHeatmapDefaults.HeaderRowHeight))
            seasons.forEach { seasonRow ->
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .height(SeriesHeatmapDefaults.CellHeight)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            id = R.string.series_graph_season_short,
                            seasonRow.seasonNumber
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(SeriesHeatmapDefaults.SeasonColumnGap))

        Column(
            verticalArrangement = Arrangement.spacedBy(SeriesHeatmapDefaults.CellGap),
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(horizontalScrollState)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SeriesHeatmapDefaults.CellGap),
                modifier = Modifier.height(SeriesHeatmapDefaults.HeaderRowHeight)
            ) {
                for (episodeIndex in 1..maxEpisodeCount) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.width(SeriesHeatmapDefaults.CellWidth)
                    ) {
                        Text(
                            text = stringResource(
                                id = R.string.series_graph_episode_short,
                                episodeIndex
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }

            seasons.forEach { seasonRow ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SeriesHeatmapDefaults.CellGap)
                ) {
                    seasonRow.episodes.forEach { episodeCell ->
                        val isSelected =
                            selectedEpisode?.seasonNumber == episodeCell.seasonNumber &&
                                    selectedEpisode.episodeNumber == episodeCell.episodeNumber
                        HeatmapEpisodeCellItem(
                            episodeCell = episodeCell,
                            unratedText = unratedText,
                            isSelected = isSelected,
                            onClick = { onEpisodeSelected(episodeCell) }
                        )
                    }

                    val emptySlotCount = maxEpisodeCount - seasonRow.episodes.size
                    if (emptySlotCount > 0) {
                        repeat(emptySlotCount) {
                            Spacer(
                                modifier = Modifier
                                    .width(SeriesHeatmapDefaults.CellWidth)
                                    .height(SeriesHeatmapDefaults.CellHeight)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapEpisodeCellItem(
    episodeCell: HeatmapEpisodeCell,
    unratedText: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val cellColors = SeriesHeatmapPalette.colorsForTier(episodeCell.tier)
    val cellDescription = if (episodeCell.tier != EpisodeRatingTier.Unrated) {
        stringResource(
            id = R.string.series_graph_cell_cd,
            episodeCell.seasonNumber,
            episodeCell.episodeNumber,
            episodeCell.formattedRating
        )
    } else {
        stringResource(
            id = R.string.series_graph_cell_unrated_cd,
            episodeCell.seasonNumber,
            episodeCell.episodeNumber
        )
    }
    val borderStroke = when {
        isSelected -> BorderStroke(width = 2.dp, color = MaterialTheme.colorScheme.onSurface)
        episodeCell.tier == EpisodeRatingTier.Unrated -> BorderStroke(
            width = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )

        else -> null
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(SeriesHeatmapDefaults.CellCornerRadius),
        color = cellColors.containerColor,
        border = borderStroke,
        modifier = Modifier
            .width(SeriesHeatmapDefaults.CellWidth)
            .height(SeriesHeatmapDefaults.CellHeight)
            .semantics { contentDescription = cellDescription }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = episodeCell.formattedRating.ifEmpty { unratedText },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = cellColors.contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun SelectedEpisodeDetailRow(
    episodeCell: HeatmapEpisodeCell,
    onOpenEpisodeDetails: (HeatmapEpisodeCell) -> Unit,
    modifier: Modifier = Modifier
) {
    val tierColors = SeriesHeatmapPalette.colorsForTier(episodeCell.tier)
    val unratedText = stringResource(id = R.string.series_graph_unrated)
    val votesLabel = if (episodeCell.voteCount > 0) {
        stringResource(id = R.string.series_graph_votes_format, episodeCell.voteCount)
    } else {
        null
    }
    val metadataText = remember(votesLabel, episodeCell.displayAirDate) {
        buildList {
            if (votesLabel != null) add(votesLabel)
            episodeCell.displayAirDate?.takeIf { date -> date.isNotBlank() }?.let { date ->
                add(date)
            }
        }.joinToString(separator = " · ")
    }

    Surface(
        onClick = { onOpenEpisodeDetails(episodeCell) },
        color = Color.Transparent,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.medium, vertical = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(SeriesHeatmapDefaults.CellCornerRadius),
                color = tierColors.containerColor,
                modifier = Modifier
                    .width(44.dp)
                    .height(SeriesHeatmapDefaults.CellHeight)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = episodeCell.formattedRating.ifEmpty { unratedText },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = tierColors.contentColor,
                        maxLines = 1
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(
                            id = R.string.episode_code,
                            episodeCell.seasonNumber,
                            episodeCell.episodeNumber
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = episodeCell.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (metadataText.isNotEmpty()) {
                    Text(
                        text = metadataText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(id = R.string.series_graph_open_episode_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun SeriesHeatmapShimmer(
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
        Column(
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            modifier = Modifier.padding(MaterialTheme.spacing.medium)
        ) {
            ShimmerPlaceholder(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(20.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
            repeat(3) {
                ShimmerPlaceholder(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SeriesHeatmapDefaults.CellHeight)
                        .clip(RoundedCornerShape(SeriesHeatmapDefaults.CellCornerRadius))
                )
            }
        }
    }
}
