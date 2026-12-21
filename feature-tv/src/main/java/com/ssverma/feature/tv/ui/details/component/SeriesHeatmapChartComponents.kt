package com.ssverma.feature.tv.ui.details.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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
internal fun SeriesHeatmapLegend(modifier: Modifier = Modifier) {
    val legendItems = remember {
        listOf(
            EpisodeRatingTier.Masterpiece to R.string.series_graph_legend_masterpiece,
            EpisodeRatingTier.Great to R.string.series_graph_legend_great,
            EpisodeRatingTier.Good to R.string.series_graph_legend_good,
            EpisodeRatingTier.Mixed to R.string.series_graph_legend_mixed,
            EpisodeRatingTier.Low to R.string.series_graph_legend_low
        )
    }
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)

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
                    style = labelStyle,
                    color = labelColor,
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
    val labelIndices = remember(ratedSeasons.size) {
        if (ratedSeasons.size <= 7) {
            ratedSeasons.indices.toList()
        } else {
            val lastIndex = ratedSeasons.lastIndex
            listOf(0, lastIndex / 2, lastIndex).distinct()
        }
    }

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

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(SeriesHeatmapDefaults.SparklineHeight)
                .drawWithCache {
                    val horizontalPadding = 10.dp.toPx()
                    val verticalPadding = 8.dp.toPx()
                    val usableWidth = (size.width - horizontalPadding * 2f).coerceAtLeast(1f)
                    val usableHeight = (size.height - verticalPadding * 2f).coerceAtLeast(1f)
                    val valueRange = (maxRating - minRating).coerceAtLeast(0.5f)
                    val gridStrokeWidth = 1.dp.toPx()
                    val outerDotRadius = 4.dp.toPx()
                    val innerDotRadius = 1.8.dp.toPx()
                    val stepX = usableWidth / (ratedSeasons.size - 1)
                    val gridPositions = floatArrayOf(
                        verticalPadding,
                        verticalPadding + usableHeight * 0.5f,
                        verticalPadding + usableHeight
                    )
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
                            if (pointIndex == 0) moveTo(point.x, point.y) else lineTo(
                                point.x,
                                point.y
                            )
                        }
                    }
                    val areaPath = Path().apply {
                        addPath(linePath)
                        lineTo(points.last().x, size.height - verticalPadding)
                        lineTo(points.first().x, size.height - verticalPadding)
                        close()
                    }
                    val fillBrush = Brush.verticalGradient(
                        colors = listOf(fillTopColor, fillBottomColor),
                        startY = verticalPadding,
                        endY = size.height - verticalPadding
                    )
                    val lineStroke = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )

                    onDrawBehind {
                        gridPositions.forEach { gridY ->
                            drawLine(
                                color = gridColor,
                                start = Offset(x = horizontalPadding, y = gridY),
                                end = Offset(x = size.width - horizontalPadding, y = gridY),
                                strokeWidth = gridStrokeWidth
                            )
                        }
                        drawPath(path = areaPath, brush = fillBrush)
                        drawPath(path = linePath, color = lineColor, style = lineStroke)
                        points.forEach { point ->
                            drawCircle(color = lineColor, radius = outerDotRadius, center = point)
                            drawCircle(
                                color = dotCenterColor,
                                radius = innerDotRadius,
                                center = point
                            )
                        }
                    }
                }
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        ) {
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
    selectedEpisodeProvider: () -> HeatmapEpisodeCell?,
    onEpisodeSelected: (HeatmapEpisodeCell) -> Unit,
    modifier: Modifier = Modifier
) {
    if (seasons.isEmpty() || maxEpisodeCount <= 0) return

    val density = LocalDensity.current
    val horizontalScrollState = rememberScrollState()
    val textMeasurer = rememberTextMeasurer()
    val unratedText = stringResource(id = R.string.series_graph_unrated)
    val seasonLabelPrefix = stringResource(id = R.string.series_graph_season_short)
    val episodeLabelPrefix = stringResource(id = R.string.series_graph_episode_short)

    val unratedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val unratedContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val unratedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val selectedBorderColor = MaterialTheme.colorScheme.onSurface
    val seasonTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val headerTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)

    val tierColorMap = remember(unratedContainerColor, unratedContentColor) {
        mapOf(
            EpisodeRatingTier.Masterpiece to SeriesHeatmapPalette.Masterpiece,
            EpisodeRatingTier.Great to SeriesHeatmapPalette.Great,
            EpisodeRatingTier.Good to SeriesHeatmapPalette.Good,
            EpisodeRatingTier.Mixed to SeriesHeatmapPalette.Mixed,
            EpisodeRatingTier.Low to SeriesHeatmapPalette.Low,
            EpisodeRatingTier.Unrated to HeatmapCellColors(
                unratedContainerColor,
                unratedContentColor
            )
        )
    }

    val seasonLabelStyle = MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
        color = seasonTextColor
    )
    val headerLabelStyle = MaterialTheme.typography.labelSmall.copy(
        fontFeatureSettings = "tnum",
        color = headerTextColor
    )
    val cellBaseStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum"
    )

    val totalHeightDp = remember(seasons.size) {
        SeriesHeatmapDefaults.HeaderRowHeight +
                SeriesHeatmapDefaults.CellGap +
                (SeriesHeatmapDefaults.CellHeight * seasons.size) +
                (SeriesHeatmapDefaults.CellGap * (seasons.size - 1).coerceAtLeast(0))
    }
    val totalGridWidthDp = remember(maxEpisodeCount) {
        (SeriesHeatmapDefaults.CellWidth * maxEpisodeCount) +
                (SeriesHeatmapDefaults.CellGap * (maxEpisodeCount - 1).coerceAtLeast(0))
    }

    val cellWidthPx = with(density) { SeriesHeatmapDefaults.CellWidth.toPx() }
    val cellHeightPx = with(density) { SeriesHeatmapDefaults.CellHeight.toPx() }
    val headerHeightPx = with(density) { SeriesHeatmapDefaults.HeaderRowHeight.toPx() }
    val cellGapPx = with(density) { SeriesHeatmapDefaults.CellGap.toPx() }
    val columnStridePx = cellWidthPx + cellGapPx
    val rowStridePx = cellHeightPx + cellGapPx
    val topRowOffsetPx = headerHeightPx + cellGapPx

    val seasonLayouts = remember(seasons, seasonLabelPrefix, seasonLabelStyle) {
        seasons.map { seasonRow ->
            textMeasurer.measure(
                text = String.format(seasonLabelPrefix, seasonRow.seasonNumber),
                style = seasonLabelStyle,
                maxLines = 1
            )
        }
    }
    val headerLayouts = remember(maxEpisodeCount, episodeLabelPrefix, headerLabelStyle) {
        (1..maxEpisodeCount).map { episodeIndex ->
            textMeasurer.measure(
                text = String.format(episodeLabelPrefix, episodeIndex),
                style = headerLabelStyle,
                maxLines = 1
            )
        }
    }
    val cellLayouts = remember(seasons, unratedText, cellBaseStyle, tierColorMap) {
        val textCache = HashMap<Pair<String, Color>, TextLayoutResult>()
        seasons.map { seasonRow ->
            seasonRow.episodes.map { episodeCell ->
                val label = episodeCell.formattedRating.ifEmpty { unratedText }
                val textColor =
                    (tierColorMap[episodeCell.tier] ?: SeriesHeatmapPalette.Low).contentColor
                textCache.getOrPut(label to textColor) {
                    textMeasurer.measure(
                        text = label,
                        style = cellBaseStyle.copy(color = textColor),
                        maxLines = 1
                    )
                }
            }
        }
    }

    Row(modifier = modifier.fillMaxWidth()) {
        // Pinned season labels rendered in a single Canvas
        Spacer(
            modifier = Modifier
                .width(SeriesHeatmapDefaults.SeasonLabelWidth)
                .height(totalHeightDp)
                .drawWithCache {
                    onDrawBehind {
                        seasonLayouts.forEachIndexed { rowIndex, layoutResult ->
                            val rowTop = topRowOffsetPx + rowIndex * rowStridePx
                            drawText(
                                textLayoutResult = layoutResult,
                                topLeft = Offset(
                                    x = 0f,
                                    y = rowTop + (cellHeightPx - layoutResult.size.height) * 0.5f
                                )
                            )
                        }
                    }
                }
        )

        Spacer(modifier = Modifier.width(SeriesHeatmapDefaults.SeasonColumnGap))

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val viewportWidthPx = with(density) { maxWidth.toPx() }
            val cornerRadiusPx = with(density) { SeriesHeatmapDefaults.CellCornerRadius.toPx() }
            val cornerRadius = CornerRadius(x = cornerRadiusPx, y = cornerRadiusPx)
            val cellSize = Size(width = cellWidthPx, height = cellHeightPx)
            val unratedStrokeWidthPx = with(density) { 0.5.dp.toPx() }
            val unratedInsetPx = unratedStrokeWidthPx * 0.5f
            val unratedStroke = Stroke(width = unratedStrokeWidthPx)
            val unratedBorderSize = Size(
                width = cellWidthPx - unratedStrokeWidthPx,
                height = cellHeightPx - unratedStrokeWidthPx
            )
            val unratedCornerRadiusPx = (cornerRadiusPx - unratedInsetPx).coerceAtLeast(0f)
            val unratedCornerRadius =
                CornerRadius(x = unratedCornerRadiusPx, y = unratedCornerRadiusPx)

            val selectedStrokeWidthPx = with(density) { 2.dp.toPx() }
            val selectedInsetPx = selectedStrokeWidthPx * 0.5f
            val selectedStroke = Stroke(width = selectedStrokeWidthPx)
            val selectedBorderSize = Size(
                width = cellWidthPx - selectedStrokeWidthPx,
                height = cellHeightPx - selectedStrokeWidthPx
            )
            val selectedCornerRadiusPx = (cornerRadiusPx - selectedInsetPx).coerceAtLeast(0f)
            val selectedCornerRadius =
                CornerRadius(x = selectedCornerRadiusPx, y = selectedCornerRadiusPx)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(horizontalScrollState)
            ) {
                Spacer(
                    modifier = Modifier
                        .width(totalGridWidthDp)
                        .height(totalHeightDp)
                        .pointerInput(seasons, maxEpisodeCount) {
                            detectTapGestures { tapOffset ->
                                val adjustedY = tapOffset.y - topRowOffsetPx
                                if (adjustedY < 0f) return@detectTapGestures
                                val rowIndex = (adjustedY / rowStridePx).toInt()
                                val columnIndex = (tapOffset.x / columnStridePx).toInt()
                                if (rowIndex !in seasons.indices) return@detectTapGestures
                                val rowOffsetY = adjustedY - rowIndex * rowStridePx
                                val colOffsetX = tapOffset.x - columnIndex * columnStridePx
                                if (rowOffsetY > cellHeightPx || colOffsetX > cellWidthPx) return@detectTapGestures
                                val tappedEpisode =
                                    seasons[rowIndex].episodes.getOrNull(columnIndex)
                                if (tappedEpisode != null) {
                                    onEpisodeSelected(tappedEpisode)
                                }
                            }
                        }
                        .drawWithCache {
                            onDrawBehind {
                                val scrollX = horizontalScrollState.value.toFloat()
                                val firstVisibleCol = ((scrollX - columnStridePx) / columnStridePx)
                                    .toInt()
                                    .coerceIn(0, maxEpisodeCount - 1)
                                val lastVisibleCol =
                                    ((scrollX + viewportWidthPx + columnStridePx) / columnStridePx)
                                        .toInt()
                                        .coerceIn(0, maxEpisodeCount - 1)
                                val selectedEpisode = selectedEpisodeProvider()

                                for (colIndex in firstVisibleCol..lastVisibleCol) {
                                    val headerLayout = headerLayouts[colIndex]
                                    val colLeft = colIndex * columnStridePx
                                    drawText(
                                        textLayoutResult = headerLayout,
                                        topLeft = Offset(
                                            x = colLeft + (cellWidthPx - headerLayout.size.width) * 0.5f,
                                            y = (headerHeightPx - headerLayout.size.height) * 0.5f
                                        )
                                    )
                                }

                                seasons.forEachIndexed { rowIndex, seasonRow ->
                                    val rowTop = topRowOffsetPx + rowIndex * rowStridePx
                                    val rowMaxCol =
                                        lastVisibleCol.coerceAtMost(seasonRow.episodes.lastIndex)
                                    for (colIndex in firstVisibleCol..rowMaxCol) {
                                        val episodeCell = seasonRow.episodes[colIndex]
                                        val colLeft = colIndex * columnStridePx
                                        val topLeft = Offset(x = colLeft, y = rowTop)
                                        val cellColors = tierColorMap[episodeCell.tier]
                                            ?: SeriesHeatmapPalette.Low

                                        drawRoundRect(
                                            color = cellColors.containerColor,
                                            topLeft = topLeft,
                                            size = cellSize,
                                            cornerRadius = cornerRadius
                                        )

                                        val isSelected =
                                            selectedEpisode?.seasonNumber == episodeCell.seasonNumber &&
                                                    selectedEpisode.episodeNumber == episodeCell.episodeNumber
                                        if (isSelected) {
                                            drawRoundRect(
                                                color = selectedBorderColor,
                                                topLeft = Offset(
                                                    x = colLeft + selectedInsetPx,
                                                    y = rowTop + selectedInsetPx
                                                ),
                                                size = selectedBorderSize,
                                                cornerRadius = selectedCornerRadius,
                                                style = selectedStroke
                                            )
                                        } else if (episodeCell.tier == EpisodeRatingTier.Unrated) {
                                            drawRoundRect(
                                                color = unratedBorderColor,
                                                topLeft = Offset(
                                                    x = colLeft + unratedInsetPx,
                                                    y = rowTop + unratedInsetPx
                                                ),
                                                size = unratedBorderSize,
                                                cornerRadius = unratedCornerRadius,
                                                style = unratedStroke
                                            )
                                        }

                                        val textLayout = cellLayouts[rowIndex][colIndex]
                                        drawText(
                                            textLayoutResult = textLayout,
                                            topLeft = Offset(
                                                x = colLeft + (cellWidthPx - textLayout.size.width) * 0.5f,
                                                y = rowTop + (cellHeightPx - textLayout.size.height) * 0.5f
                                            )
                                        )
                                    }
                                }
                            }
                        }
                )
            }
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
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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
internal fun SeriesHeatmapShimmer(modifier: Modifier = Modifier) {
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
