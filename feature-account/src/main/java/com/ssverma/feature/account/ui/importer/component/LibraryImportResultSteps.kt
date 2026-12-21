package com.ssverma.feature.account.ui.importer.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.account.R
import com.ssverma.feature.account.ui.importer.LibraryImportErrorType
import com.ssverma.shared.domain.model.library.ImportReport

@Composable
internal fun ImportCompletedStep(
    report: ImportReport,
    onImportAnotherClick: () -> Unit,
    onDoneClick: () -> Unit
) {
    var showUnmatchedList by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smallMedium),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(ResultIconSize)
            )
            Text(
                text = stringResource(id = R.string.library_import_complete_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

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
                SummaryMetricRow(
                    label = stringResource(id = R.string.library_import_result_history),
                    value = report.importedWatchHistoryCount.toString()
                )
                SummaryMetricRow(
                    label = stringResource(id = R.string.library_import_result_watchlist),
                    value = report.importedWatchlistCount.toString()
                )
                SummaryMetricRow(
                    label = stringResource(id = R.string.library_import_result_diary),
                    value = report.importedDiaryCount.toString()
                )
                SummaryMetricRow(
                    label = stringResource(id = R.string.library_import_result_existing),
                    value = report.alreadyPresentCount.toString()
                )
                if (report.unmatchedTitles.isNotEmpty()) {
                    SummaryMetricRow(
                        label = stringResource(id = R.string.library_import_result_unmatched),
                        value = report.unmatchedTitles.size.toString()
                    )
                }
            }
        }

        if (report.unmatchedTitles.isNotEmpty()) {
            TextButton(onClick = { showUnmatchedList = !showUnmatchedList }) {
                Text(text = stringResource(id = R.string.library_import_view_unmatched))
                Icon(
                    imageVector = if (showUnmatchedList) {
                        Icons.Rounded.ExpandLess
                    } else {
                        Icons.Rounded.ExpandMore
                    },
                    contentDescription = null
                )
            }
            if (showUnmatchedList) {
                Text(
                    text = report.unmatchedTitles.take(MaxUnmatchedPreviewCount).joinToString(
                        separator = ", "
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = onDoneClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(id = R.string.library_import_done))
        }

        OutlinedButton(
            onClick = onImportAnotherClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(id = R.string.library_import_another))
        }
    }
}

@Composable
internal fun ImportErrorStep(
    errorType: LibraryImportErrorType,
    onRetryClick: () -> Unit
) {
    val errorMessageResId = when (errorType) {
        LibraryImportErrorType.UNREADABLE_FILE -> R.string.library_import_error_unreadable
        LibraryImportErrorType.FILE_TOO_LARGE -> R.string.library_import_error_too_large
        LibraryImportErrorType.EMPTY_FILE -> R.string.library_import_error_empty
        LibraryImportErrorType.UNRECOGNIZED_FORMAT -> R.string.library_import_error_format
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smallMedium),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(InfoCardRadius),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smallMedium),
                modifier = Modifier.padding(MaterialTheme.spacing.medium)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = stringResource(id = errorMessageResId),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        Button(
            onClick = onRetryClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(id = R.string.library_import_choose_another))
        }
    }
}

@Composable
internal fun SummaryMetricRow(
    label: String,
    value: String
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private val ResultIconSize = 24.dp
private const val MaxUnmatchedPreviewCount = 12
