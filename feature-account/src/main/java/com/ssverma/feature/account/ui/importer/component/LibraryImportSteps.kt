package com.ssverma.feature.account.ui.importer.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.account.R
import com.ssverma.shared.domain.model.library.ImportProgress
import com.ssverma.shared.domain.model.library.ImportSource
import com.ssverma.shared.domain.model.library.ParsedImportFile

@Composable
internal fun ImportIdleStep(
    onChooseFileClick: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smallMedium),
        modifier = Modifier.fillMaxWidth()
    ) {
        SupportedFormatCard(
            title = stringResource(id = R.string.library_import_letterboxd_title),
            subtitle = stringResource(id = R.string.library_import_letterboxd_files)
        )

        SupportedFormatCard(
            title = stringResource(id = R.string.library_import_imdb_title),
            subtitle = stringResource(id = R.string.library_import_imdb_files)
        )

        Surface(
            shape = RoundedCornerShape(InfoCardRadius),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                modifier = Modifier.padding(MaterialTheme.spacing.smallMedium)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(SmallIconSize)
                )
                Text(
                    text = stringResource(id = R.string.library_import_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))

        Button(
            onClick = onChooseFileClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Rounded.UploadFile,
                contentDescription = null,
                modifier = Modifier.size(ButtonIconSize)
            )
            Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
            Text(text = stringResource(id = R.string.library_import_choose_file))
        }
    }
}

@Composable
internal fun ImportPreviewStep(
    fileName: String?,
    parsedFile: ParsedImportFile,
    onImportClick: () -> Unit,
    onChooseAnotherFileClick: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smallMedium),
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedCard(
            shape = RoundedCornerShape(InfoCardRadius),
            colors = CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            border = BorderStroke(
                width = CardBorderWidth,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                modifier = Modifier.padding(MaterialTheme.spacing.medium)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = stringResource(id = parsedFile.source.toLabelResId()),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(
                            horizontal = MaterialTheme.spacing.smallMedium,
                            vertical = MaterialTheme.spacing.extraSmall
                        )
                    )
                }

                if (!fileName.isNullOrBlank()) {
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                SummaryMetricRow(
                    label = stringResource(id = R.string.library_import_detected_titles),
                    value = parsedFile.rows.size.toString()
                )
                if (parsedFile.diaryCandidateCount > 0) {
                    SummaryMetricRow(
                        label = stringResource(id = R.string.library_import_target_diary),
                        value = parsedFile.diaryCandidateCount.toString()
                    )
                }
                if (parsedFile.watchlistCandidateCount > 0) {
                    SummaryMetricRow(
                        label = stringResource(id = R.string.library_import_target_watchlist),
                        value = parsedFile.watchlistCandidateCount.toString()
                    )
                }
                if (parsedFile.skippedRowCount > 0) {
                    SummaryMetricRow(
                        label = stringResource(id = R.string.library_import_skipped_rows),
                        value = parsedFile.skippedRowCount.toString()
                    )
                }
            }
        }

        Button(
            onClick = onImportClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = pluralStringResource(
                    id = R.plurals.library_import_start_action,
                    count = parsedFile.rows.size,
                    parsedFile.rows.size
                )
            )
        }

        OutlinedButton(
            onClick = onChooseAnotherFileClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(id = R.string.library_import_choose_another))
        }
    }
}

@Composable
internal fun ImportProgressStep(
    progress: ImportProgress,
    onCancelClick: () -> Unit
) {
    val animatedFraction by animateFloatAsState(
        targetValue = progress.progressFraction,
        animationSpec = tween(durationMillis = ProgressAnimMillis, easing = FastOutSlowInEasing),
        label = "LibraryImportProgress"
    )
    val fillColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smallMedium),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(
                id = R.string.library_import_progress_counter,
                progress.processedCount,
                progress.totalCount
            ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ProgressTrackHeight)
                .clip(CircleShape)
                .background(trackColor)
                .drawBehind {
                    val fraction = animatedFraction.coerceIn(0f, 1f)
                    if (fraction > 0f) {
                        val width = (size.width * fraction)
                            .coerceAtLeast(size.height)
                            .coerceAtMost(size.width)
                        val radius = size.height / 2f
                        drawRoundRect(
                            color = fillColor,
                            size = Size(width = width, height = size.height),
                            cornerRadius = CornerRadius(x = radius, y = radius)
                        )
                    }
                }
        )

        Text(
            text = progress.currentTitle.ifBlank {
                stringResource(id = R.string.library_import_matching_title)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = stringResource(
                id = R.string.library_import_progress_stats,
                progress.matchedCount,
                progress.skippedCount
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedButton(
            onClick = onCancelClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(id = R.string.cancel))
        }
    }
}

@Composable
private fun SupportedFormatCard(
    title: String,
    subtitle: String
) {
    OutlinedCard(
        shape = RoundedCornerShape(InfoCardRadius),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            width = CardBorderWidth,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smallMedium),
            modifier = Modifier.padding(MaterialTheme.spacing.smallMedium)
        ) {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(ButtonIconSize)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun ImportSource.toLabelResId(): Int = when (this) {
    ImportSource.LETTERBOXD_DIARY -> R.string.library_import_source_letterboxd_diary
    ImportSource.LETTERBOXD_RATINGS -> R.string.library_import_source_letterboxd_ratings
    ImportSource.LETTERBOXD_WATCHED -> R.string.library_import_source_letterboxd_watched
    ImportSource.LETTERBOXD_WATCHLIST -> R.string.library_import_source_letterboxd_watchlist
    ImportSource.IMDB_RATINGS -> R.string.library_import_source_imdb_ratings
    ImportSource.IMDB_WATCHLIST -> R.string.library_import_source_imdb_watchlist
    ImportSource.IMDB_LIST -> R.string.library_import_source_imdb_list
}

internal val InfoCardRadius = 16.dp
internal val CardBorderWidth = 1.dp
private val SmallIconSize = 18.dp
private val ButtonIconSize = 20.dp
private val ProgressTrackHeight = 8.dp
private const val ProgressAnimMillis = 280
