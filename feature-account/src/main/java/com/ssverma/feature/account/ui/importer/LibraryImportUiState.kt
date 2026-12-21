package com.ssverma.feature.account.ui.importer

import androidx.compose.runtime.Immutable
import com.ssverma.shared.domain.model.library.ImportProgress
import com.ssverma.shared.domain.model.library.ImportReport
import com.ssverma.shared.domain.model.library.ParsedImportFile

enum class LibraryImportStep {
    IDLE,
    PREVIEW,
    IMPORTING,
    COMPLETED,
    ERROR
}

enum class LibraryImportErrorType {
    UNREADABLE_FILE,
    FILE_TOO_LARGE,
    EMPTY_FILE,
    UNRECOGNIZED_FORMAT
}

@Immutable
data class LibraryImportUiState(
    val step: LibraryImportStep = LibraryImportStep.IDLE,
    val selectedFileName: String? = null,
    val parsedFile: ParsedImportFile? = null,
    val progress: ImportProgress? = null,
    val report: ImportReport? = null,
    val errorType: LibraryImportErrorType? = null
)
