package com.ssverma.feature.account.ui.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ssverma.core.ui.layout.ShowTimeBottomSheet
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.account.R
import com.ssverma.feature.account.ui.importer.component.ImportCompletedStep
import com.ssverma.feature.account.ui.importer.component.ImportErrorStep
import com.ssverma.feature.account.ui.importer.component.ImportIdleStep
import com.ssverma.feature.account.ui.importer.component.ImportPreviewStep
import com.ssverma.feature.account.ui.importer.component.ImportProgressStep

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryImportBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryImportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onCsvFileSelected(
                contentResolver = context.contentResolver,
                uri = uri
            )
        }
    }

    val handleDismiss = {
        viewModel.reset()
        onDismissRequest()
    }

    val launchCsvPicker = {
        documentPickerLauncher.launch(SupportedCsvMimeTypes)
    }

    ShowTimeBottomSheet(
        onDismissRequest = handleDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = SheetTopCornerRadius, topEnd = SheetTopCornerRadius),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = MaterialTheme.spacing.medium)
                .padding(bottom = MaterialTheme.spacing.medium)
        ) {
            ImportSheetHeader(
                onDismiss = handleDismiss
            )

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

            when (uiState.step) {
                LibraryImportStep.IDLE -> {
                    ImportIdleStep(onChooseFileClick = launchCsvPicker)
                }

                LibraryImportStep.PREVIEW -> {
                    val parsedFile = uiState.parsedFile
                    if (parsedFile != null) {
                        ImportPreviewStep(
                            fileName = uiState.selectedFileName,
                            parsedFile = parsedFile,
                            onImportClick = viewModel::startImport,
                            onChooseAnotherFileClick = launchCsvPicker
                        )
                    } else {
                        ImportIdleStep(onChooseFileClick = launchCsvPicker)
                    }
                }

                LibraryImportStep.IMPORTING -> {
                    uiState.progress?.let { progress ->
                        ImportProgressStep(
                            progress = progress,
                            onCancelClick = viewModel::cancelImport
                        )
                    }
                }

                LibraryImportStep.COMPLETED -> {
                    uiState.report?.let { report ->
                        ImportCompletedStep(
                            report = report,
                            onImportAnotherClick = {
                                viewModel.reset()
                                launchCsvPicker()
                            },
                            onDoneClick = handleDismiss
                        )
                    }
                }

                LibraryImportStep.ERROR -> {
                    ImportErrorStep(
                        errorType = uiState.errorType ?: LibraryImportErrorType.UNRECOGNIZED_FORMAT,
                        onRetryClick = launchCsvPicker
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportSheetHeader(onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smallMedium),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(HeaderIconBoxSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(HeaderIconSize)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.library_import_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(id = R.string.library_import_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(id = R.string.library_import_close_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val SheetTopCornerRadius = 28.dp
private val HeaderIconBoxSize = 40.dp
private val HeaderIconSize = 20.dp
private val SupportedCsvMimeTypes = arrayOf(
    "text/csv",
    "text/comma-separated-values",
    "text/plain",
    "application/octet-stream"
)
