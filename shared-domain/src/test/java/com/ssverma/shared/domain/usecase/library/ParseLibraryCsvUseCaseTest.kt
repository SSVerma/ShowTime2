package com.ssverma.shared.domain.usecase.library

import com.google.common.truth.Truth.assertThat
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.library.CsvParseResult
import com.ssverma.shared.domain.model.library.ImportSource
import com.ssverma.shared.domain.model.library.ImportTarget
import org.junit.Before
import org.junit.Test

class ParseLibraryCsvUseCaseTest {

    private lateinit var useCase: ParseLibraryCsvUseCase

    @Before
    fun setUp() {
        useCase = ParseLibraryCsvUseCase()
    }

    @Test
    fun `parses Letterboxd diary csv with quoted multiline reviews and rewatches`() {
        val csv = """
            Date,Name,Year,Letterboxd URI,Rating,Rewatch,Tags,Watched Date,Review
            2025-01-12,"Heat, Expanded",1995,https://boxd.it/1,4.5,Yes,"classic",2025-01-10,"Best ""heist"" scene ever.
Still electric."
            2025-01-15,Arrival,2016,https://boxd.it/2,5.0,No,,2025-01-14,Stunning
        """.trimIndent()

        val result = useCase(rawCsvContent = csv, fileName = "diary.csv")
        assertThat(result).isInstanceOf(CsvParseResult.Success::class.java)

        val parsedFile = (result as CsvParseResult.Success).parsedFile
        assertThat(parsedFile.source).isEqualTo(ImportSource.LETTERBOXD_DIARY)
        assertThat(parsedFile.rows).hasSize(2)

        val firstRow = parsedFile.rows[0]
        assertThat(firstRow.title).isEqualTo("Heat, Expanded")
        assertThat(firstRow.year).isEqualTo(1995)
        assertThat(firstRow.userRatingOutOfFive).isEqualTo(4.5f)
        assertThat(firstRow.isRewatch).isTrue()
        assertThat(firstRow.review).contains("Best \"heist\" scene ever.")
        assertThat(firstRow.review).contains("Still electric.")
        assertThat(firstRow.target).isEqualTo(ImportTarget.DIARY)
    }

    @Test
    fun `disambiguates Letterboxd watched csv from watchlist csv by file name`() {
        val csv = """
            Date,Name,Year,Letterboxd URI
            2024-05-01,Dune: Part Two,2024,https://boxd.it/dune2
        """.trimIndent()

        val watchedResult = useCase(rawCsvContent = csv, fileName = "watched.csv")
                as CsvParseResult.Success
        val watchlistResult = useCase(rawCsvContent = csv, fileName = "watchlist.csv")
                as CsvParseResult.Success

        assertThat(watchedResult.parsedFile.source).isEqualTo(ImportSource.LETTERBOXD_WATCHED)
        assertThat(watchedResult.parsedFile.rows.first().target)
            .isEqualTo(ImportTarget.WATCH_HISTORY)

        assertThat(watchlistResult.parsedFile.source).isEqualTo(ImportSource.LETTERBOXD_WATCHLIST)
        assertThat(watchlistResult.parsedFile.rows.first().target)
            .isEqualTo(ImportTarget.WATCHLIST)
    }

    @Test
    fun `parses IMDb ratings csv with imdb ids tv hints and 10-to-5 star scaling`() {
        val csv = "\uFEFF" + """
            Const,Your Rating,Date Rated,Title,URL,Title Type,IMDb Rating,Runtime (mins),Year,Genres,Num Votes,Release Date,Directors
            tt0111161,10,2024-02-01,The Shawshank Redemption,https://imdb.com/title/tt0111161,movie,9.3,142,1994,Drama,2800000,1994-10-14,Frank Darabont
            tt0903747,9,2024-02-03,Breaking Bad,https://imdb.com/title/tt0903747,tvSeries,9.5,49,2008,Drama,2100000,2008-01-20,
        """.trimIndent()

        val result = useCase(rawCsvContent = csv, fileName = "ratings.csv")
        assertThat(result).isInstanceOf(CsvParseResult.Success::class.java)

        val parsedFile = (result as CsvParseResult.Success).parsedFile
        assertThat(parsedFile.source).isEqualTo(ImportSource.IMDB_RATINGS)
        assertThat(parsedFile.rows).hasSize(2)

        assertThat(parsedFile.rows[0].imdbId).isEqualTo("tt0111161")
        assertThat(parsedFile.rows[0].userRatingOutOfFive).isEqualTo(5.0f)
        assertThat(parsedFile.rows[0].mediaTypeHint).isEqualTo(MediaType.Movie)
        assertThat(parsedFile.rows[0].target).isEqualTo(ImportTarget.DIARY)

        assertThat(parsedFile.rows[1].imdbId).isEqualTo("tt0903747")
        assertThat(parsedFile.rows[1].userRatingOutOfFive).isEqualTo(4.5f)
        assertThat(parsedFile.rows[1].mediaTypeHint).isEqualTo(MediaType.Tv)
    }

    @Test
    fun `returns unrecognized format for arbitrary csv headers`() {
        val csv = """
            foo,bar,baz
            1,2,3
        """.trimIndent()

        val result = useCase(rawCsvContent = csv, fileName = "random.csv")
        assertThat(result).isEqualTo(CsvParseResult.UnrecognizedFormat)
    }

    @Test
    fun `returns empty file for blank csv input`() {
        val result = useCase(rawCsvContent = "   \n  ", fileName = "empty.csv")
        assertThat(result).isEqualTo(CsvParseResult.EmptyFile)
    }
}
