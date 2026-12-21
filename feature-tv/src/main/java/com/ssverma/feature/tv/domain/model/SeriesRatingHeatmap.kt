package com.ssverma.feature.tv.domain.model

import androidx.compose.runtime.Immutable
import com.ssverma.shared.domain.model.tv.TvEpisode
import com.ssverma.shared.domain.model.tv.TvSeason
import java.util.Locale

enum class EpisodeRatingTier {
    Masterpiece,
    Great,
    Good,
    Mixed,
    Low,
    Unrated
}

fun classifyEpisodeRatingTier(
    voteAvg: Float,
    voteCount: Int
): EpisodeRatingTier {
    if (voteCount <= 0 || voteAvg <= 0f) {
        return EpisodeRatingTier.Unrated
    }
    return when {
        voteAvg >= 9.0f -> EpisodeRatingTier.Masterpiece
        voteAvg >= 8.0f -> EpisodeRatingTier.Great
        voteAvg >= 7.0f -> EpisodeRatingTier.Good
        voteAvg >= 6.0f -> EpisodeRatingTier.Mixed
        else -> EpisodeRatingTier.Low
    }
}

@Immutable
data class HeatmapEpisodeCell(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val voteAvg: Float,
    val formattedRating: String,
    val voteCount: Int,
    val displayAirDate: String?,
    val tier: EpisodeRatingTier
)

@Immutable
data class HeatmapSeasonRow(
    val seasonNumber: Int,
    val title: String,
    val averageRating: Float?,
    val formattedAverage: String,
    val episodes: List<HeatmapEpisodeCell>
)

@Immutable
data class SeriesRatingHeatmap(
    val seasons: List<HeatmapSeasonRow>,
    val maxEpisodeCount: Int,
    val overallAverage: Float?,
    val formattedOverallAverage: String,
    val ratedEpisodeCount: Int,
    val totalEpisodeCount: Int,
    val highestRatedEpisode: HeatmapEpisodeCell?,
    val topSeason: HeatmapSeasonRow?,
    val totalRegularSeasons: Int,
    val hasMoreSeasons: Boolean
)

fun buildSeriesRatingHeatmap(
    fetchedSeasons: List<TvSeason>,
    totalRegularSeasons: Int
): SeriesRatingHeatmap {
    val sortedSeasons = fetchedSeasons.sortedBy { season -> season.seasonNumber }

    val seasonRows = sortedSeasons.map { season ->
        val sortedEpisodes = season.episodes.sortedBy { episode -> episode.episodeNumber }
        val episodeCells = sortedEpisodes.map { episode ->
            episode.toHeatmapEpisodeCell(fallbackSeasonNumber = season.seasonNumber)
        }
        val ratedCells = episodeCells.filter { cell -> cell.tier != EpisodeRatingTier.Unrated }
        val seasonAverage = if (ratedCells.isNotEmpty()) {
            ratedCells.map { cell -> cell.voteAvg }.average().toFloat()
        } else {
            null
        }
        HeatmapSeasonRow(
            seasonNumber = season.seasonNumber,
            title = season.title,
            averageRating = seasonAverage,
            formattedAverage = seasonAverage.formatRatingOrEmpty(),
            episodes = episodeCells
        )
    }

    val allEpisodes = seasonRows.flatMap { row -> row.episodes }
    val allRatedCells = allEpisodes
        .filter { cell -> cell.tier != EpisodeRatingTier.Unrated }

    val overallAverage = if (allRatedCells.isNotEmpty()) {
        allRatedCells.map { cell -> cell.voteAvg }.average().toFloat()
    } else {
        null
    }

    val highestRatedEpisode = allRatedCells.maxWithOrNull(
        compareBy<HeatmapEpisodeCell> { cell -> cell.voteAvg }
            .thenBy { cell -> cell.voteCount }
    )

    val topSeason = seasonRows
        .filter { row -> row.averageRating != null }
        .maxByOrNull { row -> row.averageRating ?: 0f }

    val maxEpisodeCount = seasonRows.maxOfOrNull { row -> row.episodes.size } ?: 0

    return SeriesRatingHeatmap(
        seasons = seasonRows,
        maxEpisodeCount = maxEpisodeCount,
        overallAverage = overallAverage,
        formattedOverallAverage = overallAverage.formatRatingOrEmpty(),
        ratedEpisodeCount = allRatedCells.size,
        totalEpisodeCount = allEpisodes.size,
        highestRatedEpisode = highestRatedEpisode,
        topSeason = topSeason,
        totalRegularSeasons = totalRegularSeasons,
        hasMoreSeasons = sortedSeasons.size < totalRegularSeasons
    )
}

private fun TvEpisode.toHeatmapEpisodeCell(
    fallbackSeasonNumber: Int
): HeatmapEpisodeCell {
    val tier = classifyEpisodeRatingTier(
        voteAvg = voteAvg,
        voteCount = voteCount
    )
    return HeatmapEpisodeCell(
        seasonNumber = if (seasonNumber > 0) seasonNumber else fallbackSeasonNumber,
        episodeNumber = episodeNumber,
        title = title,
        voteAvg = voteAvg,
        formattedRating = if (tier != EpisodeRatingTier.Unrated) {
            formatRatingValue(voteAvg)
        } else {
            ""
        },
        voteCount = voteCount,
        displayAirDate = displayAirDate,
        tier = tier
    )
}

private fun Float?.formatRatingOrEmpty(): String {
    return if (this != null && this > 0f) {
        formatRatingValue(this)
    } else {
        ""
    }
}

private fun formatRatingValue(value: Float): String {
    return String.format(Locale.US, "%.1f", value)
}
