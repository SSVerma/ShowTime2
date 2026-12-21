package com.ssverma.feature.account.ui.importer

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ssverma.shared.domain.model.library.CsvParseResult
import com.ssverma.shared.domain.model.library.ImportEvent
import com.ssverma.shared.domain.model.library.ImportProgress
import com.ssverma.shared.domain.repository.LibraryImportRepository
import com.ssverma.shared.domain.usecase.library.ParseLibraryCsvUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class LibraryImportViewModel @Inject constructor(
    private val parseLibraryCsvUseCase: ParseLibraryCsvUseCase,
    private val libraryImportRepository: LibraryImportRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryImportUiState())
    val uiState = _uiState.asStateFlow()

    private var importJob: Job? = null

    fun onCsvFileSelected(
        contentResolver: ContentResolver,
        uri: Uri
    ) {
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                readCsvDocument(contentResolver = contentResolver, uri = uri)
            }

            when (readResult) {
                is DocumentReadResult.Error -> {
                    _uiState.value = LibraryImportUiState(
                        step = LibraryImportStep.ERROR,
                        errorType = readResult.errorType
                    )
                }

                is DocumentReadResult.Loaded -> {
                    val parseResult = withContext(Dispatchers.Default) {
                        parseLibraryCsvUseCase(
                            rawCsvContent = readResult.content,
                            fileName = readResult.displayName
                        )
                    }
                    when (parseResult) {
                        is CsvParseResult.Success -> {
                            _uiState.value = LibraryImportUiState(
                                step = LibraryImportStep.PREVIEW,
                                selectedFileName = readResult.displayName,
                                parsedFile = parseResult.parsedFile
                            )
                        }

                        CsvParseResult.EmptyFile -> {
                            _uiState.value = LibraryImportUiState(
                                step = LibraryImportStep.ERROR,
                                selectedFileName = readResult.displayName,
                                errorType = LibraryImportErrorType.EMPTY_FILE
                            )
                        }

                        CsvParseResult.UnrecognizedFormat -> {
                            _uiState.value = LibraryImportUiState(
                                step = LibraryImportStep.ERROR,
                                selectedFileName = readResult.displayName,
                                errorType = LibraryImportErrorType.UNRECOGNIZED_FORMAT
                            )
                        }
                    }
                }
            }
        }
    }

    fun startImport() {
        val parsedFile = _uiState.value.parsedFile ?: return
        if (importJob?.isActive == true) return

        _uiState.update { state ->
            state.copy(
                step = LibraryImportStep.IMPORTING,
                progress = ImportProgress(
                    processedCount = 0,
                    totalCount = parsedFile.rows.size,
                    matchedCount = 0,
                    skippedCount = 0,
                    currentTitle = parsedFile.rows.firstOrNull()?.title.orEmpty()
                )
            )
        }

        importJob = viewModelScope.launch {
            try {
                libraryImportRepository.importCsvRows(parsedFile).collect { event ->
                    when (event) {
                        is ImportEvent.Progress -> {
                            _uiState.update { state ->
                                state.copy(progress = event.progress)
                            }
                        }

                        is ImportEvent.Completed -> {
                            _uiState.update { state ->
                                state.copy(
                                    step = LibraryImportStep.COMPLETED,
                                    report = event.report
                                )
                            }
                        }
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update { state ->
                    state.copy(
                        step = LibraryImportStep.PREVIEW,
                        progress = null
                    )
                }
            }
        }
    }

    fun cancelImport() {
        importJob?.cancel()
        importJob = null
    }

    fun reset() {
        importJob?.cancel()
        importJob = null
        _uiState.value = LibraryImportUiState()
    }

    private fun readCsvDocument(
        contentResolver: ContentResolver,
        uri: Uri
    ): DocumentReadResult {
        return runCatching {
            var displayName: String? = null
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex >= 0) {
                            displayName = cursor.getString(nameIndex)
                        }
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                            val fileSizeBytes = cursor.getLong(sizeIndex)
                            if (fileSizeBytes > MAX_CSV_FILE_SIZE_BYTES) {
                                return DocumentReadResult.Error(LibraryImportErrorType.FILE_TOO_LARGE)
                            }
                        }
                    }
                }

            val content = contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readNBytes(MAX_CSV_FILE_SIZE_BYTES + 1)
                if (bytes.size > MAX_CSV_FILE_SIZE_BYTES) {
                    return DocumentReadResult.Error(LibraryImportErrorType.FILE_TOO_LARGE)
                }
                bytes.toString(Charsets.UTF_8)
            } ?: return DocumentReadResult.Error(LibraryImportErrorType.UNREADABLE_FILE)

            DocumentReadResult.Loaded(
                displayName = displayName,
                content = content
            )
        }.getOrElse {
            DocumentReadResult.Error(LibraryImportErrorType.UNREADABLE_FILE)
        }
    }

    private sealed interface DocumentReadResult {
        data class Loaded(
            val displayName: String?,
            val content: String
        ) : DocumentReadResult

        data class Error(
            val errorType: LibraryImportErrorType
        ) : DocumentReadResult
    }

    private companion object {
        const val MAX_CSV_FILE_SIZE_BYTES = 5 * 1024 * 1024
    }
}
