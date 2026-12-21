package com.ssverma.shared.domain.model.library

import com.ssverma.shared.domain.model.MediaType

enum class ImportSource {
    LETTERBOXD_DIARY,
    LETTERBOXD_RATINGS,
    LETTERBOXD_WATCHED,
    LETTERBOXD_WATCHLIST,
    IMDB_RATINGS,
    IMDB_WATCHLIST,
    IMDB_LIST
}

enum class ImportTarget {
    WATCH_HISTORY,
    WATCHLIST,
    DIARY
}

data class ParsedImportRow(
    val title: String,
    val year: Int? = null,
    val imdbId: String? = null,
    val mediaTypeHint: MediaType? = null,
    val userRatingOutOfFive: Float? = null,
    val review: String = "",
    val isRewatch: Boolean = false,
    val loggedAtEpochMs: Long? = null,
    val target: ImportTarget
)

data class ParsedImportFile(
    val source: ImportSource,
    val rows: List<ParsedImportRow>,
    val skippedRowCount: Int = 0
) {
    val diaryCandidateCount: Int
        get() = rows.count { row ->
            row.target == ImportTarget.DIARY ||
                    row.userRatingOutOfFive != null ||
                    row.review.isNotBlank()
        }

    val watchlistCandidateCount: Int
        get() = rows.count { row -> row.target == ImportTarget.WATCHLIST }

    val historyCandidateCount: Int
        get() = rows.count { row ->
            row.target == ImportTarget.WATCH_HISTORY || row.target == ImportTarget.DIARY
        }
}

sealed interface CsvParseResult {
    data class Success(val parsedFile: ParsedImportFile) : CsvParseResult
    data object EmptyFile : CsvParseResult
    data object UnrecognizedFormat : CsvParseResult
}

data class ImportProgress(
    val processedCount: Int,
    val totalCount: Int,
    val matchedCount: Int,
    val skippedCount: Int,
    val currentTitle: String
) {
    val progressFraction: Float
        get() = if (totalCount <= 0) {
            0f
        } else {
            (processedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
        }
}

data class ImportReport(
    val source: ImportSource,
    val totalRows: Int,
    val importedWatchHistoryCount: Int,
    val importedWatchlistCount: Int,
    val importedDiaryCount: Int,
    val alreadyPresentCount: Int,
    val unmatchedTitles: List<String>,
    val skippedRowCount: Int,
    val wasCancelled: Boolean = false
) {
    val totalImportedCount: Int
        get() = importedWatchHistoryCount + importedWatchlistCount + importedDiaryCount
}

sealed interface ImportEvent {
    data class Progress(val progress: ImportProgress) : ImportEvent
    data class Completed(val report: ImportReport) : ImportEvent
}
