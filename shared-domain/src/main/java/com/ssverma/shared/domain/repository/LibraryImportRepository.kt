package com.ssverma.shared.domain.repository

import com.ssverma.shared.domain.model.library.ImportEvent
import com.ssverma.shared.domain.model.library.ParsedImportFile
import kotlinx.coroutines.flow.Flow

interface LibraryImportRepository {
    fun importCsvRows(parsedFile: ParsedImportFile): Flow<ImportEvent>
}
