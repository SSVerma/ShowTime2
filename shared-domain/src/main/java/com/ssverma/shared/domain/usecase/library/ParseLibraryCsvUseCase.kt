package com.ssverma.shared.domain.usecase.library

import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.CsvParseResult
import com.ssverma.shared.domain.model.library.ImportSource
import com.ssverma.shared.domain.model.library.ImportTarget
import com.ssverma.shared.domain.model.library.ParsedImportFile
import com.ssverma.shared.domain.model.library.ParsedImportRow
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject

class ParseLibraryCsvUseCase @Inject constructor() {

    operator fun invoke(
        rawCsvContent: String,
        fileName: String? = null
    ): CsvParseResult {
        val cleanedContent = rawCsvContent.removePrefix(UTF8_BOM)
        if (cleanedContent.isBlank()) {
            return CsvParseResult.EmptyFile
        }

        val parsedTable = parseRfc4180Csv(cleanedContent)
        if (parsedTable.isEmpty()) {
            return CsvParseResult.EmptyFile
        }

        val headerIndexByName = parsedTable.first()
            .mapIndexed { columnIndex, header ->
                header.trim().lowercase() to columnIndex
            }
            .toMap()

        val source = detectSource(
            headers = headerIndexByName.keys,
            fileName = fileName
        ) ?: return CsvParseResult.UnrecognizedFormat

        val dataRows = parsedTable.drop(1)
        val parsedRows = mutableListOf<ParsedImportRow>()
        var skippedRowCount = 0

        dataRows.forEach { columns ->
            val mappedRow = when (source) {
                ImportSource.LETTERBOXD_DIARY,
                ImportSource.LETTERBOXD_RATINGS,
                ImportSource.LETTERBOXD_WATCHED,
                ImportSource.LETTERBOXD_WATCHLIST -> {
                    parseLetterboxdRow(
                        source = source,
                        columns = columns,
                        headerIndexByName = headerIndexByName
                    )
                }

                ImportSource.IMDB_RATINGS,
                ImportSource.IMDB_WATCHLIST,
                ImportSource.IMDB_LIST -> {
                    parseImdbRow(
                        source = source,
                        columns = columns,
                        headerIndexByName = headerIndexByName
                    )
                }
            }

            if (mappedRow != null) {
                parsedRows.add(mappedRow)
            } else if (columns.any { cell -> cell.isNotBlank() }) {
                skippedRowCount++
            }
        }

        if (parsedRows.isEmpty()) {
            return CsvParseResult.EmptyFile
        }

        return CsvParseResult.Success(
            parsedFile = ParsedImportFile(
                source = source,
                rows = parsedRows,
                skippedRowCount = skippedRowCount
            )
        )
    }

    private fun detectSource(
        headers: Set<String>,
        fileName: String?
    ): ImportSource? {
        val normalizedFileName = fileName.orEmpty().lowercase()

        if ("const" in headers && "title" in headers) {
            return when {
                "your rating" in headers || normalizedFileName.contains("rating") -> {
                    ImportSource.IMDB_RATINGS
                }

                normalizedFileName.contains("watchlist") -> ImportSource.IMDB_WATCHLIST
                else -> ImportSource.IMDB_LIST
            }
        }

        if ("name" in headers && "year" in headers) {
            return when {
                "watched date" in headers || "rewatch" in headers -> ImportSource.LETTERBOXD_DIARY
                "rating" in headers -> ImportSource.LETTERBOXD_RATINGS
                normalizedFileName.contains("watched") &&
                        !normalizedFileName.contains("watchlist") -> ImportSource.LETTERBOXD_WATCHED

                else -> ImportSource.LETTERBOXD_WATCHLIST
            }
        }

        return null
    }

    private fun parseLetterboxdRow(
        source: ImportSource,
        columns: List<String>,
        headerIndexByName: Map<String, Int>
    ): ParsedImportRow? {
        val title = columns.valueFor(headerIndexByName, "name").trim()
        if (title.isBlank()) return null

        val year = columns.valueFor(headerIndexByName, "year").trim().toIntOrNull()
        val rating = columns.valueFor(headerIndexByName, "rating")
            .trim()
            .toFloatOrNull()
            ?.coerceIn(MIN_STAR_RATING, MAX_STAR_RATING)
        val review = columns.valueFor(headerIndexByName, "review").trim()
        val isRewatch = columns.valueFor(headerIndexByName, "rewatch")
            .trim()
            .equals("yes", ignoreCase = true)
        val rawDate = columns.valueFor(headerIndexByName, "watched date")
            .ifBlank { columns.valueFor(headerIndexByName, "date") }
            .trim()
        val loggedAtEpochMs = parseIsoDateEpochMs(rawDate)

        val target = when (source) {
            ImportSource.LETTERBOXD_WATCHLIST -> ImportTarget.WATCHLIST
            ImportSource.LETTERBOXD_WATCHED -> ImportTarget.WATCH_HISTORY
            ImportSource.LETTERBOXD_DIARY,
            ImportSource.LETTERBOXD_RATINGS -> {
                if (rating != null || review.isNotBlank()) {
                    ImportTarget.DIARY
                } else {
                    ImportTarget.WATCH_HISTORY
                }
            }

            else -> ImportTarget.WATCHLIST
        }

        return ParsedImportRow(
            title = title,
            year = year,
            imdbId = null,
            mediaTypeHint = MediaType.Movie,
            userRatingOutOfFive = rating,
            review = review,
            isRewatch = isRewatch,
            loggedAtEpochMs = loggedAtEpochMs,
            target = target
        )
    }

    private fun parseImdbRow(
        source: ImportSource,
        columns: List<String>,
        headerIndexByName: Map<String, Int>
    ): ParsedImportRow? {
        val rawImdbId = columns.valueFor(headerIndexByName, "const").trim()
        val imdbId = rawImdbId.takeIf { value -> IMDB_ID_PATTERN.matches(value) }
        val title = columns.valueFor(headerIndexByName, "title").trim()
        if (title.isBlank() && imdbId == null) return null

        val year = columns.valueFor(headerIndexByName, "year").trim().toIntOrNull()
        val titleType = columns.valueFor(headerIndexByName, "title type").trim().lowercase()
        val mediaTypeHint = mapImdbTitleType(titleType)

        val ratingOutOfTen = columns.valueFor(headerIndexByName, "your rating")
            .trim()
            .toFloatOrNull()
        val ratingOutOfFive = ratingOutOfTen
            ?.div(IMDB_TO_STAR_DIVISOR)
            ?.coerceIn(MIN_STAR_RATING, MAX_STAR_RATING)

        val rawDate = columns.valueFor(headerIndexByName, "date rated")
            .ifBlank { columns.valueFor(headerIndexByName, "created") }
            .trim()
        val loggedAtEpochMs = parseIsoDateEpochMs(rawDate)

        val target = when {
            ratingOutOfFive != null -> ImportTarget.DIARY
            source == ImportSource.IMDB_RATINGS -> ImportTarget.WATCH_HISTORY
            else -> ImportTarget.WATCHLIST
        }

        return ParsedImportRow(
            title = title,
            year = year,
            imdbId = imdbId,
            mediaTypeHint = mediaTypeHint,
            userRatingOutOfFive = ratingOutOfFive,
            review = "",
            isRewatch = false,
            loggedAtEpochMs = loggedAtEpochMs,
            target = target
        )
    }

    private fun mapImdbTitleType(titleType: String): MediaType? {
        return when {
            titleType.contains("tv series") ||
                    titleType.contains("tvseries") ||
                    titleType.contains("miniseries") ||
                    titleType.contains("tv mini") -> MediaType.Tv

            titleType.contains("movie") ||
                    titleType.contains("film") ||
                    titleType.contains("short") -> MediaType.Movie

            else -> null
        }
    }

    private fun parseIsoDateEpochMs(rawDate: String): Long? {
        if (rawDate.isBlank()) return null
        val dateToken = rawDate.take(ISO_DATE_LENGTH)
        return runCatching {
            LocalDate.parse(dateToken)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }

    private fun List<String>.valueFor(
        headerIndexByName: Map<String, Int>,
        columnName: String
    ): String {
        val index = headerIndexByName[columnName] ?: return ""
        return getOrNull(index).orEmpty()
    }

    private fun parseRfc4180Csv(content: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var insideQuotes = false
        var charIndex = 0

        while (charIndex < content.length) {
            val currentChar = content[charIndex]
            when {
                insideQuotes -> {
                    if (currentChar == '"') {
                        val nextChar = content.getOrNull(charIndex + 1)
                        if (nextChar == '"') {
                            currentField.append('"')
                            charIndex++
                        } else {
                            insideQuotes = false
                        }
                    } else {
                        currentField.append(currentChar)
                    }
                }

                currentChar == '"' -> insideQuotes = true
                currentChar == ',' -> {
                    currentRow.add(currentField.toString())
                    currentField.clear()
                }

                currentChar == '\r' || currentChar == '\n' -> {
                    if (currentChar == '\r' && content.getOrNull(charIndex + 1) == '\n') {
                        charIndex++
                    }
                    currentRow.add(currentField.toString())
                    currentField.clear()
                    if (currentRow.any { cell -> cell.isNotEmpty() }) {
                        rows.add(currentRow)
                    }
                    currentRow = mutableListOf()
                }

                else -> currentField.append(currentChar)
            }
            charIndex++
        }

        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString())
            if (currentRow.any { cell -> cell.isNotEmpty() }) {
                rows.add(currentRow)
            }
        }

        return rows
    }

    private companion object {
        const val UTF8_BOM = "\uFEFF"
        const val MIN_STAR_RATING = 0.5f
        const val MAX_STAR_RATING = 5.0f
        const val IMDB_TO_STAR_DIVISOR = 2f
        const val ISO_DATE_LENGTH = 10
        val IMDB_ID_PATTERN = Regex("^tt\\d+$", RegexOption.IGNORE_CASE)
    }
}
